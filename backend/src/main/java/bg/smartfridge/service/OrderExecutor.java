package bg.smartfridge.service;

import bg.smartfridge.domain.EventType;
import bg.smartfridge.domain.NotificationType;
import bg.smartfridge.domain.OrderLine;
import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.domain.PaymentType;
import bg.smartfridge.domain.Policy;
import bg.smartfridge.domain.PurchaseOrder;
import bg.smartfridge.domain.ShoppingStatus;
import bg.smartfridge.domain.StockRule;
import bg.smartfridge.repo.OfferRepository;
import bg.smartfridge.repo.PolicyRepository;
import bg.smartfridge.repo.PurchaseOrderRepository;
import bg.smartfridge.repo.ShoppingItemRepository;
import bg.smartfridge.repo.StockRuleRepository;
import bg.smartfridge.security.AuthUser;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Стъпките, които местят пари и стока. Всеки публичен метод е една неделима транзакция: ако нещо в него се провали,
 * нито портфейлът, нито складът, нито хладилникът се променят.
 */
@Service
@Transactional
public class OrderExecutor {

    public static final int MAX_PAYMENT_ATTEMPTS = 3;
    private static final Set<OrderStatus> PLACED =
            EnumSet.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);

    private final HouseholdGuard guard;
    private final PurchaseOrderRepository orders;
    private final PolicyRepository policies;
    private final OfferRepository offers;
    private final ShoppingItemRepository shopping;
    private final StockRuleRepository rules;
    private final PaymentService payments;
    private final FridgeService fridge;
    private final OrderDecider decider;
    private final JournalService journal;
    private final Clock clock;

    public OrderExecutor(HouseholdGuard guard, PurchaseOrderRepository orders, PolicyRepository policies,
                         OfferRepository offers, ShoppingItemRepository shopping, StockRuleRepository rules,
                         PaymentService payments, FridgeService fridge, OrderDecider decider, JournalService journal,
                         Clock clock) {
        this.guard = guard;
        this.orders = orders;
        this.policies = policies;
        this.offers = offers;
        this.shopping = shopping;
        this.rules = rules;
        this.payments = payments;
        this.fridge = fridge;
        this.decider = decider;
        this.journal = journal;
        this.clock = clock;
    }

    /**
     * Плаща и изпраща поръчката: намалява склада на търговеца и блокира сумата.
     * Повторно извикване за вече платена поръчка не прави нищо.
     *
     * @param automatic true, когато я пуска системата: тогава всички правила се проверяват още веднъж
     */
    public void place(Long householdId, Long orderId, String actor, boolean automatic) {
        guard.lock(householdId);
        PurchaseOrder order = find(householdId, orderId);
        if (PLACED.contains(order.getStatus())) {
            return;
        }
        if (!order.getStatus().isPending()) {
            throw BusinessException.conflict("Поръчка №" + orderId + " вече е отказана.");
        }
        Policy policy = policies.findByHouseholdId(householdId).orElseThrow();

        if (automatic) {
            if (order.getStatus() != OrderStatus.SCHEDULED) {
                return;
            }
            decider.decide(order, policy);
            if (order.getStatus() != OrderStatus.SCHEDULED) {
                journal.audit(householdId, JournalService.SYSTEM, "Спряно автоматично плащане", order.getDecisionNote(), orderId);
                journal.notify(householdId, NotificationType.APPROVAL, "Поръчка №" + orderId + " чака одобрение",
                        "Правилата вече не позволяват да тръгне сама. " + order.getDecisionNote(), orderId);
                return;
            }
        }

        // Редът по оферта е еднакъв за всички, за да не се заключат взаимно две поръчки.
        order.getLines().stream().sorted(Comparator.comparing(line -> line.getOffer().getId())).forEach(line -> {
            if (offers.takeStock(line.getOffer().getId(), line.getPacks()) == 0) {
                throw new OutOfStockException(order.getMerchant().getName() + " вече няма достатъчно от „"
                        + line.getProduct().getName() + "“ (" + line.getBrand() + ").");
            }
        });
        payments.authorize(order, policy);

        order.setStatus(OrderStatus.PAID);
        order.setPlacedAt(clock.instant());
        order.setReviewUntil(null);
        order.setFailureNote(null);
        order.setApprovedBy(automatic ? null : actor);
        String how = order.getPaymentType() == PaymentType.CASH
                ? " ще се платят в брой при доставката." : " са блокирани до доставката.";
        journal.audit(householdId, actor, automatic ? "Автоматично плащане" : "Одобрено плащане",
                Texts.money(order.getTotal()) + " за " + order.getMerchant().getName() + ". " + order.getDecisionNote(), orderId);
        journal.notify(householdId, NotificationType.PAYMENT, "Поръчка №" + orderId + " е изпратена към "
                + order.getMerchant().getName(), Texts.money(order.getTotal()) + how, orderId);
        warnAboutBudget(order, policy);

        if (policy.isInstantDelivery()) {
            receive(order, Map.of(), actor);
        }
    }

    /**
     * Приема доставката: таксува само реално доставеното и го слага в хладилника.
     *
     * @param deliveredPacks доставени опаковки по ред; липсващ ред значи „всичко е доставено“
     */
    public void deliver(AuthUser user, Long orderId, Map<Long, Integer> deliveredPacks) {
        guard.lock(user.householdId());
        PurchaseOrder order = find(user.householdId(), orderId);
        if (order.getStatus() == OrderStatus.DELIVERED) {
            return;
        }
        if (!order.getStatus().isInTransit()) {
            throw BusinessException.conflict("Поръчката още не е платена и не може да бъде приета.");
        }
        receive(order, deliveredPacks, user.name());
    }

    private void receive(PurchaseOrder order, Map<Long, Integer> deliveredPacks, String actor) {
        BigDecimal charged = BigDecimal.ZERO;
        boolean partial = false;
        for (OrderLine line : order.getLines()) {
            int delivered = deliveredPacks.getOrDefault(line.getId(), line.getPacks());
            if (delivered < 0 || delivered > line.getPacks()) {
                throw BusinessException.invalid("Доставеното от „" + line.getProduct().getName() + "“ трябва да е между 0 и "
                        + line.getPacks() + ".");
            }
            line.setDeliveredPacks(delivered);
            partial |= delivered < line.getPacks();
            if (delivered > 0) {
                charged = charged.add(line.getPackPrice().multiply(BigDecimal.valueOf(delivered)));
                fridge.store(order.getHouseholdId(), line.getProduct(),
                        line.getPackSize().multiply(BigDecimal.valueOf(delivered)), line.getBrand(), null,
                        EventType.DELIVERED, actor, "Поръчка №" + order.getId());
            }
        }
        if (charged.signum() > 0) {
            charged = charged.add(order.getDeliveryFee());
        }
        payments.capture(order, charged);
        order.setChargedTotal(charged);
        order.setStatus(OrderStatus.DELIVERED);
        order.setDeliveredAt(clock.instant());
        order.setReceiptNumber("SF-%d-%06d".formatted(LocalDate.now(clock).getYear(), order.getId()));
        shopping.deleteAll(shopping.findByOrderId(order.getId()));

        String detail = "Таксувани " + Texts.money(charged) + (partial
                ? " за реално доставеното вместо " + Texts.money(order.getTotal()) : "")
                + ". Бележка " + order.getReceiptNumber() + ".";
        journal.audit(order.getHouseholdId(), actor, "Приета доставка", detail, order.getId());
        journal.notify(order.getHouseholdId(), NotificationType.DELIVERY, "Поръчка №" + order.getId() + " е доставена",
                detail, order.getId());
    }

    /** Отказва поръчка, преди да е изпратена. Платеното се освобождава и стоката се връща в склада. */
    public void cancel(AuthUser user, Long orderId, int snoozeDays) {
        user.requireOwner();
        guard.lock(user.householdId());
        PurchaseOrder order = find(user.householdId(), orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return;
        }
        if (order.getStatus() == OrderStatus.PAID) {
            payments.release(order);
            order.getLines().stream().sorted(Comparator.comparing(line -> line.getOffer().getId()))
                    .forEach(line -> offers.returnStock(line.getOffer().getId(), line.getPacks()));
        } else if (!order.getStatus().isPending()) {
            throw BusinessException.conflict("Поръчката вече е изпратена и не може да бъде отказана.");
        }
        close(order, snoozeDays);
        journal.audit(user.householdId(), user.name(), "Отказана поръчка", "Продуктите няма да се поръчват автоматично "
                + (snoozeDays == 1 ? "1 ден." : snoozeDays + " дни."), orderId);
    }

    /** Отбелязва неуспешен опит. Изпълнява се в нова транзакция, след като опитът е напълно отменен. */
    public void recordFailure(Long householdId, Long orderId, BusinessException failure) {
        guard.lock(householdId);
        PurchaseOrder order = find(householdId, orderId);
        if (!order.getStatus().isPending()) {
            return;
        }
        order.setReviewUntil(null);
        order.setFailureNote(failure.getMessage());
        String title;
        String next;
        if (failure instanceof OutOfStockException) {
            order.setStatus(OrderStatus.AWAITING_APPROVAL);
            order.setDecisionNote(failure.getMessage());
            title = "Поръчка №" + orderId + " трябва да се промени";
            next = " Намалете количеството или махнете продукта.";
        } else {
            Policy policy = policies.findByHouseholdId(householdId).orElseThrow();
            order.setPaymentAttempts(order.getPaymentAttempts() + 1);
            payments.recordDecline(order, policy.getPaymentType(), failure.getMessage());
            title = "Плащането по поръчка №" + orderId + " е отказано";
            if (order.getPaymentAttempts() >= MAX_PAYMENT_ATTEMPTS) {
                close(order, 1);
                next = " След " + MAX_PAYMENT_ATTEMPTS + " неуспешни опита поръчката е отказана.";
            } else {
                order.setStatus(OrderStatus.PAYMENT_FAILED);
                next = " Опит " + order.getPaymentAttempts() + " от " + MAX_PAYMENT_ATTEMPTS
                        + ". Заредете портфейла или сменете начина на плащане и опитайте пак.";
            }
        }
        journal.audit(householdId, JournalService.SYSTEM, "Неуспешно изпълнение", failure.getMessage() + next, orderId);
        journal.notify(householdId, NotificationType.ERROR, title, failure.getMessage() + next, orderId);
    }

    /** Връща пари за развалени или сгрешени продукти от доставена поръчка. */
    public void refund(AuthUser user, Long orderId, Map<Long, Integer> packs, String reason, String requestId) {
        user.requireOwner();
        guard.lock(user.householdId());
        PurchaseOrder order = find(user.householdId(), orderId);
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw BusinessException.conflict("Пари се връщат само за доставена поръчка.");
        }
        if (payments.isRefunded(order, requestId)) {
            return;
        }
        BigDecimal amount = BigDecimal.ZERO;
        for (OrderLine line : order.getLines()) {
            int count = packs.getOrDefault(line.getId(), 0);
            int left = line.getDeliveredPacks() - line.getRefundedPacks();
            if (count < 0 || count > left) {
                throw BusinessException.invalid("За „" + line.getProduct().getName() + "“ могат да се върнат най-много "
                        + left + " опаковки.");
            }
            line.setRefundedPacks(line.getRefundedPacks() + count);
            amount = amount.add(line.getPackPrice().multiply(BigDecimal.valueOf(count)));
        }
        if (amount.signum() == 0) {
            throw BusinessException.invalid("Изберете поне един продукт за връщане.");
        }
        payments.refund(order, amount, requestId);
        order.setRefundedTotal(order.getRefundedTotal().add(amount));
        journal.audit(user.householdId(), user.name(), "Върната сума", Texts.money(amount) + ". Причина: " + reason, orderId);
        journal.notify(user.householdId(), NotificationType.PAYMENT, "Върнати " + Texts.money(amount),
                "По поръчка №" + orderId + ": " + reason, orderId);
    }

    /** Симулира търговеца: платената поръчка тръгва към адреса. */
    public void ship(Long householdId, Long orderId) {
        guard.lock(householdId);
        PurchaseOrder order = find(householdId, orderId);
        if (order.getStatus() == OrderStatus.PAID) {
            order.setStatus(OrderStatus.SHIPPED);
            order.setShippedAt(clock.instant());
            journal.audit(householdId, order.getMerchant().getName(), "Изпратена пратка", "Поръчката пътува към вас.", orderId);
            journal.notify(householdId, NotificationType.DELIVERY, "Поръчка №" + orderId + " пътува към вас",
                    order.getMerchant().getName() + " я изпрати. Потвърдете, когато я получите.", orderId);
        }
    }

    private void close(PurchaseOrder order, int snoozeDays) {
        order.setStatus(OrderStatus.CANCELLED);
        order.setClosedAt(clock.instant());
        order.setReviewUntil(null);
        shopping.findByOrderId(order.getId()).forEach(item -> {
            item.setStatus(ShoppingStatus.ACCEPTED);
            item.setOrderId(null);
        });
        for (OrderLine line : order.getLines()) {
            snooze(order.getHouseholdId(), line, snoozeDays);
        }
    }

    /** Без отлагане системата би създала същата поръчка отново при следващата проверка. */
    public void snooze(Long householdId, OrderLine line, int days) {
        rules.findByProduct(householdId, line.getProduct().getId()).filter(StockRule::isAutomatic)
                .ifPresent(rule -> rule.setSnoozedUntil(clock.instant().plus(Duration.ofDays(days))));
    }

    private void warnAboutBudget(PurchaseOrder order, Policy policy) {
        BigDecimal spent = decider.spentThisMonth(order.getHouseholdId());
        BigDecimal threshold = policy.getMonthlyBudget().multiply(new BigDecimal("0.8"));
        if (policy.getMonthlyBudget().signum() > 0 && spent.compareTo(threshold) >= 0) {
            LocalDate today = LocalDate.now(clock);
            journal.notifyOnce(order.getHouseholdId(), NotificationType.BUDGET, "Минахте 80% от месечния бюджет",
                    "Похарчени и блокирани са " + Texts.money(spent) + " от " + Texts.money(policy.getMonthlyBudget()) + ".",
                    "budget-80-" + today.getYear() + "-" + today.getMonthValue());
        }
    }

    private PurchaseOrder find(Long householdId, Long orderId) {
        return orders.findByIdAndHouseholdId(orderId, householdId)
                .orElseThrow(() -> BusinessException.notFound("Поръчката"));
    }
}
