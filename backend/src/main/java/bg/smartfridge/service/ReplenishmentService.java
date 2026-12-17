package bg.smartfridge.service;

import bg.smartfridge.domain.GroupingMode;
import bg.smartfridge.domain.Merchant;
import bg.smartfridge.domain.NotificationType;
import bg.smartfridge.domain.Offer;
import bg.smartfridge.domain.OrderLine;
import bg.smartfridge.domain.OrderOrigin;
import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.domain.Policy;
import bg.smartfridge.domain.PurchaseOrder;
import bg.smartfridge.domain.ShoppingItem;
import bg.smartfridge.domain.ShoppingStatus;
import bg.smartfridge.repo.MerchantRepository;
import bg.smartfridge.repo.NotificationRepository;
import bg.smartfridge.repo.OfferRepository;
import bg.smartfridge.repo.PolicyRepository;
import bg.smartfridge.repo.PurchaseOrderRepository;
import bg.smartfridge.repo.ShoppingItemRepository;
import bg.smartfridge.security.AuthUser;
import bg.smartfridge.service.BasketPlanner.Need;
import bg.smartfridge.service.BasketPlanner.Pick;
import bg.smartfridge.service.BasketPlanner.Quote;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Превръща свършващите продукти и списъка за пазаруване в поръчки. Плащането е отделна стъпка. */
@Service
public class ReplenishmentService {

    private final HouseholdGuard guard;
    private final StockService stock;
    private final BasketPlanner planner;
    private final OrderDecider decider;
    private final JournalService journal;
    private final PolicyRepository policies;
    private final MerchantRepository merchants;
    private final OfferRepository offers;
    private final PurchaseOrderRepository orders;
    private final ShoppingItemRepository shopping;
    private final NotificationRepository notifications;
    private final Clock clock;

    public ReplenishmentService(HouseholdGuard guard, StockService stock, BasketPlanner planner, OrderDecider decider,
                                JournalService journal, PolicyRepository policies, MerchantRepository merchants,
                                OfferRepository offers, PurchaseOrderRepository orders, ShoppingItemRepository shopping,
                                NotificationRepository notifications, Clock clock) {
        this.guard = guard;
        this.stock = stock;
        this.planner = planner;
        this.decider = decider;
        this.journal = journal;
        this.policies = policies;
        this.merchants = merchants;
        this.offers = offers;
        this.orders = orders;
        this.shopping = shopping;
        this.notifications = notifications;
        this.clock = clock;
    }

    /**
     * Проверява минимумите и при нужда създава поръчка. Извиква се след всяко вадене на продукт и периодично.
     * Ако вече има непроменяна автоматична чернова, новите продукти се обединяват с нея, за да се плати една доставка.
     *
     * @return създадените поръчки
     */
    @Transactional
    public List<Long> evaluate(Long householdId) {
        guard.lock(householdId);
        Policy policy = policy(householdId);
        if (policy.getVacationUntil() != null && !LocalDate.now(clock).isAfter(policy.getVacationUntil())) {
            return List.of();
        }
        if (toReorder(stock.levels(householdId)).isEmpty()) {
            return List.of();
        }

        List<PurchaseOrder> drafts = orders.findByStatuses(householdId,
                        EnumSet.of(OrderStatus.AWAITING_APPROVAL, OrderStatus.SCHEDULED)).stream()
                .filter(order -> order.getOrigin() == OrderOrigin.AUTO && !order.isEdited()
                        && order.getPaymentAttempts() == 0)
                .toList();
        Set<Long> draftIds = drafts.stream().map(PurchaseOrder::getId).collect(Collectors.toSet());
        List<Need> needs = new ArrayList<>(toReorder(stock.levels(householdId, draftIds)).stream()
                .map(this::needFor).toList());
        List<ShoppingItem> listed = listedItems(householdId, draftIds);
        needs.addAll(needsFrom(listed));
        needs = merge(needs);

        if (policy.getGroupingMode() == GroupingMode.GROUPED && !groupIsReady(policy, needs)) {
            return List.of();
        }
        drafts.forEach(this::absorb);
        return create(policy, needs, listed, OrderOrigin.AUTO, null, JournalService.SYSTEM);
    }

    /**
     * „Поръчай сега“: всичко свършващо и всичко одобрено в списъка, без да се чака групирането.
     *
     * @param maxTotal обща сума за пазара или null
     */
    @Transactional
    public List<Long> orderNow(AuthUser user, BigDecimal maxTotal) {
        user.requireOwner();
        guard.lock(user.householdId());
        Policy policy = policy(user.householdId());
        List<ShoppingItem> listed = listedItems(user.householdId(), Set.of());
        List<Need> needs = merge(currentNeeds(user.householdId(), listed));
        if (needs.isEmpty()) {
            throw BusinessException.conflict("Няма какво да се поръча: списъкът е празен.");
        }
        List<Long> created = create(policy, needs, listed, OrderOrigin.MANUAL, maxTotal, user.name());
        if (created.isEmpty()) {
            throw BusinessException.conflict(maxTotal == null
                    ? "Никой разрешен търговец не може да изпълни списъка. Добавете продукти или разрешете още търговци."
                    : "С " + Texts.money(maxTotal) + " не може да се изпълни поръчка. Увеличете сумата.");
        }
        return created;
    }

    /** Как всеки търговец би изпълнил текущия списък. */
    @Transactional(readOnly = true)
    public List<Quote> compare(Long householdId) {
        List<Need> needs = merge(currentNeeds(householdId, listedItems(householdId, Set.of())));
        if (needs.isEmpty()) {
            return List.of();
        }
        return planner.quotes(needs, offersFor(needs), allowedMerchants(policy(householdId)));
    }

    private List<Need> currentNeeds(Long householdId, List<ShoppingItem> listed) {
        List<Need> needs = new ArrayList<>();
        for (StockLevel level : stock.levels(householdId)) {
            if (level.isLow() && level.onOrder().signum() == 0 && level.refillQuantity().signum() > 0) {
                needs.add(needFor(level));
            }
        }
        needs.addAll(needsFrom(listed));
        return needs;
    }

    private List<StockLevel> toReorder(List<StockLevel> levels) {
        Instant now = clock.instant();
        return levels.stream()
                .filter(level -> level.isLow() && !level.isSnoozed(now) && level.onOrder().signum() == 0
                        && level.refillQuantity().signum() > 0)
                .toList();
    }

    private Need needFor(StockLevel level) {
        String unit = level.product().getUnit();
        String reason = Texts.sentence("Наличност " + Texts.quantity(level.quantity(), unit) + ", минимум "
                + Texts.quantity(level.rule().getMinQuantity(), unit));
        return new Need(level.product(), level.refillQuantity(), Set.copyOf(level.rule().getBrands()), reason,
                level.quantity().signum() == 0 ? 0 : 1);
    }

    private List<ShoppingItem> listedItems(Long householdId, Set<Long> draftIds) {
        return shopping.findByStatuses(householdId, EnumSet.of(ShoppingStatus.ACCEPTED, ShoppingStatus.ORDERED)).stream()
                .filter(item -> item.getStatus() == ShoppingStatus.ACCEPTED || draftIds.contains(item.getOrderId()))
                .toList();
    }

    private List<Need> needsFrom(List<ShoppingItem> listed) {
        return listed.stream().map(item -> new Need(item.getProduct(), item.getQuantity(), Set.of(),
                "В списъка от " + item.getAddedBy() + (item.getNote() == null ? "" : " (" + item.getNote() + ")") + ".",
                2)).toList();
    }

    /** Един продукт може да е и под минимума, и в списъка: количествата се събират в един ред. */
    private static List<Need> merge(Collection<Need> needs) {
        Map<Long, Need> byProduct = new LinkedHashMap<>();
        for (Need need : needs) {
            byProduct.merge(need.product().getId(), need, (a, b) -> new Need(a.product(), a.quantity().add(b.quantity()),
                    a.brands().isEmpty() ? b.brands() : a.brands(), a.reason() + " " + b.reason(),
                    Math.min(a.priority(), b.priority())));
        }
        return new ArrayList<>(byProduct.values());
    }

    private boolean groupIsReady(Policy policy, List<Need> needs) {
        if (needs.size() >= policy.getGroupMinItems()) {
            return true;
        }
        BigDecimal minTotal = policy.getGroupMinTotal();
        return minTotal != null && planner.best(needs, offersFor(needs), allowedMerchants(policy))
                .filter(quote -> quote.subtotal().compareTo(minTotal) >= 0).isPresent();
    }

    /** Черновата се заменя от нова, по-пълна поръчка. */
    private void absorb(PurchaseOrder draft) {
        shopping.findByOrderId(draft.getId()).forEach(item -> {
            item.setStatus(ShoppingStatus.ACCEPTED);
            item.setOrderId(null);
        });
        notifications.deleteAll(notifications.findByHouseholdIdAndOrderId(draft.getHouseholdId(), draft.getId()));
        journal.audit(draft.getHouseholdId(), JournalService.SYSTEM, "Обединена чернова",
                "Чернова №" + draft.getId() + " се слива с нова поръчка, за да се плати една доставка.", draft.getId());
        orders.delete(draft);
    }

    private List<Long> create(Policy policy, List<Need> needs, List<ShoppingItem> listed, OrderOrigin origin,
                              BigDecimal maxTotal, String actor) {
        Long householdId = policy.getHouseholdId();
        List<Offer> available = offersFor(needs);
        List<Merchant> allowed = allowedMerchants(policy);
        List<Need> remaining = new ArrayList<>(needs);
        BigDecimal budgetLeft = maxTotal;
        List<Long> created = new ArrayList<>();

        while (!remaining.isEmpty()) {
            Optional<Quote> best = budgetLeft == null
                    ? planner.best(remaining, available, allowed)
                    : planner.bestWithin(remaining, available, allowed, budgetLeft);
            if (best.isEmpty()) {
                break;
            }
            Quote quote = best.get();
            PurchaseOrder order = save(policy, quote, origin, actor);
            created.add(order.getId());
            Set<Long> covered = quote.picks().stream().map(pick -> pick.need().product().getId())
                    .collect(Collectors.toSet());
            listed.stream().filter(item -> covered.contains(item.getProduct().getId())).forEach(item -> {
                item.setStatus(ShoppingStatus.ORDERED);
                item.setOrderId(order.getId());
            });
            remaining.removeIf(need -> covered.contains(need.product().getId()));
            if (budgetLeft != null) {
                budgetLeft = budgetLeft.subtract(quote.total());
            }
        }
        if (maxTotal == null) {
            reportUnavailable(householdId, remaining);
        }
        return created;
    }

    private void reportUnavailable(Long householdId, List<Need> remaining) {
        for (Need need : remaining) {
            journal.notifyOnce(householdId, NotificationType.STOCK,
                    "„" + need.product().getName() + "“ не може да се поръча",
                    need.reason() + " Никой разрешен търговец няма подходяща оферта. Проверете марките в правилото или купете продукта сами.",
                    "unavailable-" + need.product().getId() + "-" + LocalDate.now(clock));
        }
    }

    private PurchaseOrder save(Policy policy, Quote quote, OrderOrigin origin, String actor) {
        Long householdId = policy.getHouseholdId();
        PurchaseOrder order = new PurchaseOrder();
        order.setHouseholdId(householdId);
        order.setMerchant(quote.merchant());
        order.setOrigin(origin);
        order.setCreatedAt(clock.instant());
        order.setSubtotal(quote.subtotal());
        order.setDeliveryFee(quote.fee());
        order.setTotal(quote.total());
        for (Pick pick : quote.picks()) {
            OrderLine line = new OrderLine();
            line.setProduct(pick.need().product());
            line.setOffer(pick.offer());
            line.setBrand(pick.offer().getBrand());
            line.setPackSize(pick.offer().getPackSize());
            line.setPackPrice(pick.offer().getPrice());
            line.setPacks(pick.packs());
            line.setReason(Texts.limit(pick.need().reason(), 300));
            order.addLine(line);
        }
        order.setTriggerNote(Texts.limit(quote.picks().stream()
                .map(pick -> pick.need().product().getName()).collect(Collectors.joining(", ")), 400));
        decider.decide(order, policy);
        orders.save(order);

        String summary = order.getTriggerNote() + " от " + quote.merchant().getName() + ", " + Texts.money(order.getTotal());
        journal.audit(householdId, actor, "Създадена поръчка", summary + ". " + order.getDecisionNote(), order.getId());
        if (order.getStatus() == OrderStatus.SCHEDULED && policy.getReviewWindowMinutes() > 0) {
            journal.notify(householdId, NotificationType.SCHEDULED, "Поръчка №" + order.getId() + " ще тръгне сама",
                    summary + ". Можете да я промените или спрете до " + policy.getReviewWindowMinutes() + " мин.",
                    order.getId());
        } else if (order.getStatus() == OrderStatus.AWAITING_APPROVAL && origin == OrderOrigin.AUTO) {
            journal.notify(householdId, NotificationType.APPROVAL, "Поръчка №" + order.getId() + " чака одобрение",
                    summary + ". " + order.getDecisionNote(), order.getId());
        }
        return order;
    }

    private Policy policy(Long householdId) {
        return policies.findByHouseholdId(householdId).orElseThrow(() -> BusinessException.notFound("Правилата"));
    }

    private List<Merchant> allowedMerchants(Policy policy) {
        Set<Long> allowed = new HashSet<>(policy.getAllowedMerchantIds());
        return merchants.findAll().stream().filter(merchant -> allowed.contains(merchant.getId())).toList();
    }

    private List<Offer> offersFor(List<Need> needs) {
        return needs.isEmpty() ? List.of()
                : offers.findForProducts(needs.stream().map(need -> need.product().getId()).toList());
    }
}
