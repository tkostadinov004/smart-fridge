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

    public void place(Long householdId, Long orderId, String actor, boolean automatic) {
        guard.lock(householdId);
        PurchaseOrder order = find(householdId, orderId);
        if (PLACED.contains(order.getStatus())) {
            return;
        }
        if (!order.getStatus().isPending()) {
            throw BusinessException.conflict("Order #" + orderId + " has already been cancelled.");
        }
        Policy policy = policies.findByHouseholdId(householdId).orElseThrow();

        if (automatic) {
            if (order.getStatus() != OrderStatus.SCHEDULED) {
                return;
            }
            decider.decide(order, policy);
            if (order.getStatus() != OrderStatus.SCHEDULED) {
                journal.audit(householdId, JournalService.SYSTEM, "Automatic payment stopped", order.getDecisionNote(), orderId);
                journal.notify(householdId, NotificationType.APPROVAL, "Order #" + orderId + " is waiting for approval",
                        "The rules no longer allow it to proceed on its own. " + order.getDecisionNote(), orderId);
                return;
            }
        }

        order.getLines().stream().sorted(Comparator.comparing(line -> line.getOffer().getId())).forEach(line -> {
            if (offers.takeStock(line.getOffer().getId(), line.getPacks()) == 0) {
                throw new OutOfStockException(order.getMerchant().getName() + " no longer has enough of \""
                        + line.getProduct().getName() + "\" (" + line.getBrand() + ").");
            }
        });
        payments.authorize(order, policy);

        order.setStatus(OrderStatus.PAID);
        order.setPlacedAt(clock.instant());
        order.setReviewUntil(null);
        order.setFailureNote(null);
        order.setApprovedBy(automatic ? null : actor);
        String how = order.getPaymentType() == PaymentType.CASH
                ? " will be paid in cash on delivery." : " are held until delivery.";
        journal.audit(householdId, actor, automatic ? "Automatic payment" : "Approved payment",
                Texts.money(order.getTotal()) + " for " + order.getMerchant().getName() + ". " + order.getDecisionNote(), orderId);
        journal.notify(householdId, NotificationType.PAYMENT, "Order #" + orderId + " has been sent to "
                + order.getMerchant().getName(), Texts.money(order.getTotal()) + how, orderId);
        warnAboutBudget(order, policy);

        if (policy.isInstantDelivery()) {
            receive(order, Map.of(), actor);
        }
    }

    public void deliver(AuthUser user, Long orderId, Map<Long, Integer> deliveredPacks) {
        guard.lock(user.householdId());
        PurchaseOrder order = find(user.householdId(), orderId);
        if (order.getStatus() == OrderStatus.DELIVERED) {
            return;
        }
        if (!order.getStatus().isInTransit()) {
            throw BusinessException.conflict("The order has not been paid yet and cannot be received.");
        }
        receive(order, deliveredPacks, user.name());
    }

    private void receive(PurchaseOrder order, Map<Long, Integer> deliveredPacks, String actor) {
        BigDecimal charged = BigDecimal.ZERO;
        boolean partial = false;
        for (OrderLine line : order.getLines()) {
            int delivered = deliveredPacks.getOrDefault(line.getId(), line.getPacks());
            if (delivered < 0 || delivered > line.getPacks()) {
                throw BusinessException.invalid("The delivered quantity of \"" + line.getProduct().getName() + "\" must be between 0 and "
                        + line.getPacks() + ".");
            }
            line.setDeliveredPacks(delivered);
            partial |= delivered < line.getPacks();
            if (delivered > 0) {
                charged = charged.add(line.getPackPrice().multiply(BigDecimal.valueOf(delivered)));
                fridge.store(order.getHouseholdId(), line.getProduct(),
                        line.getPackSize().multiply(BigDecimal.valueOf(delivered)), line.getBrand(), null,
                        EventType.DELIVERED, actor, "Order #" + order.getId());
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

        String detail = "Charged " + Texts.money(charged) + (partial
                ? " for what was actually delivered instead of " + Texts.money(order.getTotal()) : "")
                + ". Receipt " + order.getReceiptNumber() + ".";
        journal.audit(order.getHouseholdId(), actor, "Delivery received", detail, order.getId());
        journal.notify(order.getHouseholdId(), NotificationType.DELIVERY, "Order #" + order.getId() + " has been delivered",
                detail, order.getId());
    }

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
            throw BusinessException.conflict("The order has already been sent and cannot be cancelled.");
        }
        close(order, snoozeDays);
        journal.audit(user.householdId(), user.name(), "Order cancelled", "The products will not be ordered automatically for "
                + (snoozeDays == 1 ? "1 day." : snoozeDays + " days."), orderId);
    }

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
            title = "Order #" + orderId + " needs to be changed";
            next = " Reduce the quantity or remove the product.";
        } else {
            Policy policy = policies.findByHouseholdId(householdId).orElseThrow();
            order.setPaymentAttempts(order.getPaymentAttempts() + 1);
            payments.recordDecline(order, policy.getPaymentType(), failure.getMessage());
            title = "Payment for order #" + orderId + " was declined";
            if (order.getPaymentAttempts() >= MAX_PAYMENT_ATTEMPTS) {
                close(order, 1);
                next = " After " + MAX_PAYMENT_ATTEMPTS + " failed attempts the order was cancelled.";
            } else {
                order.setStatus(OrderStatus.PAYMENT_FAILED);
                next = " Attempt " + order.getPaymentAttempts() + " of " + MAX_PAYMENT_ATTEMPTS
                        + ". Top up the wallet or change the payment method and try again.";
            }
        }
        journal.audit(householdId, JournalService.SYSTEM, "Execution failed", failure.getMessage() + next, orderId);
        journal.notify(householdId, NotificationType.ERROR, title, failure.getMessage() + next, orderId);
    }

    public void refund(AuthUser user, Long orderId, Map<Long, Integer> packs, String reason, String requestId) {
        user.requireOwner();
        guard.lock(user.householdId());
        PurchaseOrder order = find(user.householdId(), orderId);
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw BusinessException.conflict("Refunds are only possible for delivered orders.");
        }
        if (payments.isRefunded(order, requestId)) {
            return;
        }
        BigDecimal amount = BigDecimal.ZERO;
        for (OrderLine line : order.getLines()) {
            int count = packs.getOrDefault(line.getId(), 0);
            int left = line.getDeliveredPacks() - line.getRefundedPacks();
            if (count < 0 || count > left) {
                throw BusinessException.invalid("For \"" + line.getProduct().getName() + "\" at most "
                        + left + " packs can be returned.");
            }
            line.setRefundedPacks(line.getRefundedPacks() + count);
            amount = amount.add(line.getPackPrice().multiply(BigDecimal.valueOf(count)));
        }
        if (amount.signum() == 0) {
            throw BusinessException.invalid("Select at least one product to return.");
        }
        payments.refund(order, amount, requestId);
        order.setRefundedTotal(order.getRefundedTotal().add(amount));
        journal.audit(user.householdId(), user.name(), "Refund", Texts.money(amount) + ". Reason: " + reason, orderId);
        journal.notify(user.householdId(), NotificationType.PAYMENT, "Refunded " + Texts.money(amount),
                "For order #" + orderId + ": " + reason, orderId);
    }

    public void ship(Long householdId, Long orderId) {
        guard.lock(householdId);
        PurchaseOrder order = find(householdId, orderId);
        if (order.getStatus() == OrderStatus.PAID) {
            order.setStatus(OrderStatus.SHIPPED);
            order.setShippedAt(clock.instant());
            journal.audit(householdId, order.getMerchant().getName(), "Shipment sent", "The order is on its way to you.", orderId);
            journal.notify(householdId, NotificationType.DELIVERY, "Order #" + orderId + " is on its way to you",
                    order.getMerchant().getName() + " has sent it. Confirm when you receive it.", orderId);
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

    public void snooze(Long householdId, OrderLine line, int days) {
        rules.findByProduct(householdId, line.getProduct().getId()).filter(StockRule::isAutomatic)
                .ifPresent(rule -> rule.setSnoozedUntil(clock.instant().plus(Duration.ofDays(days))));
    }

    private void warnAboutBudget(PurchaseOrder order, Policy policy) {
        BigDecimal spent = decider.spentThisMonth(order.getHouseholdId());
        BigDecimal threshold = policy.getMonthlyBudget().multiply(new BigDecimal("0.8"));
        if (policy.getMonthlyBudget().signum() > 0 && spent.compareTo(threshold) >= 0) {
            LocalDate today = LocalDate.now(clock);
            journal.notifyOnce(order.getHouseholdId(), NotificationType.BUDGET, "You have passed 80% of the monthly budget",
                    "Spent and held: " + Texts.money(spent) + " of " + Texts.money(policy.getMonthlyBudget()) + ".",
                    "budget-80-" + today.getYear() + "-" + today.getMonthValue());
        }
    }

    private PurchaseOrder find(Long householdId, Long orderId) {
        return orders.findByIdAndHouseholdId(orderId, householdId)
                .orElseThrow(() -> BusinessException.notFound("Order"));
    }
}
