package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.policy.PolicyNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.NothingToOrderException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderOrigin;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.policy.GroupingMode;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;
import bg.sofia.uni.fmi.smartfridge.repository.MerchantRepository;
import bg.sofia.uni.fmi.smartfridge.repository.NotificationRepository;
import bg.sofia.uni.fmi.smartfridge.repository.OfferRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ShoppingItemRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderDecisionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.StockService;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner.Need;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner.Pick;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner.Quote;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner;
import bg.sofia.uni.fmi.smartfridge.service.engine.StockLevel;
import bg.sofia.uni.fmi.smartfridge.utils.Constants;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ReplenishmentServiceImpl implements ReplenishmentService {

    private final HouseholdGuard guard;
    private final StockService stock;
    private final BasketPlanner planner;
    private final OrderDecisionService decider;
    private final JournalService journal;
    private final PolicyRepository policies;
    private final MerchantRepository merchants;
    private final OfferRepository offers;
    private final PurchaseOrderRepository orders;
    private final ShoppingItemRepository shopping;
    private final NotificationRepository notifications;
    private final Clock clock;

    public ReplenishmentServiceImpl(HouseholdGuard guard, StockService stock, BasketPlanner planner, OrderDecisionService decider,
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

    @Transactional
    @Override
    public List<UUID> evaluate(UUID householdId) {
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
        Set<UUID> draftIds = drafts.stream().map(PurchaseOrder::getId).collect(Collectors.toSet());
        List<Need> needs = new ArrayList<>(toReorder(stock.levels(householdId, draftIds)).stream()
                .map(this::needFor).toList());
        List<ShoppingItem> listed = listedItems(householdId, draftIds);
        needs.addAll(needsFrom(listed));
        needs = merge(needs);

        if (policy.getGroupingMode() == GroupingMode.GROUPED && !groupIsReady(policy, needs)) {
            return List.of();
        }
        drafts.forEach(this::absorb);
        return create(policy, needs, listed, OrderOrigin.AUTO, null, null, Constants.SYSTEM_ACTOR, true);
    }

    @Transactional
    @Override
    public List<UUID> orderNow(AuthUser user, BigDecimal maxTotal, UUID merchantId) {
        guard.lock(user.householdId());
        Policy policy = policy(user.householdId());
        List<ShoppingItem> listed = itemsToOrder(user);
        List<Need> needs = merge(currentNeeds(user.householdId(), listed));
        if (needs.isEmpty()) {
            throw new NothingToOrderException(ExceptionMessages.Shopping.emptyList());
        }
        Merchant chosen = merchantId == null ? null : allowedMerchants(policy).stream()
                .filter(merchant -> merchant.getId().equals(merchantId)).findFirst()
                .orElseThrow(() -> new InvalidRequestException(ExceptionMessages.Shopping.merchantNotAllowed()));
        List<UUID> created = create(policy, needs, listed, OrderOrigin.MANUAL, maxTotal, chosen, user.name(),
                user.role() != Role.OWNER);
        if (created.isEmpty()) {
            if (maxTotal != null) {
                throw new NothingToOrderException(ExceptionMessages.Shopping.budgetTooLow(TextUtils.money(maxTotal)));
            }
            throw new NothingToOrderException(chosen == null ? ExceptionMessages.Shopping.noMerchant()
                    : ExceptionMessages.Shopping.merchantCannotFulfil(chosen.getName(), TextUtils.money(chosen.getMinOrder())));
        }
        return created;
    }

    @Transactional(readOnly = true)
    @Override
    public List<Quote> compare(AuthUser user) {
        List<Need> needs = merge(currentNeeds(user.householdId(), itemsToOrder(user)));
        if (needs.isEmpty()) {
            return List.of();
        }
        return planner.quotes(needs, offersFor(needs), allowedMerchants(policy(user.householdId())));
    }

    private List<Need> currentNeeds(UUID householdId, List<ShoppingItem> listed) {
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
        String reason = TextUtils.sentence("Stock " + TextUtils.quantity(level.quantity(), unit) + ", minimum "
                + TextUtils.quantity(level.rule().getMinQuantity(), unit));
        return new Need(level.product(), level.refillQuantity(), Set.copyOf(level.rule().getBrands()), reason,
                level.quantity().signum() == 0 ? 0 : 1);
    }

    private List<ShoppingItem> listedItems(UUID householdId, Set<UUID> draftIds) {
        return shopping.findByStatuses(householdId, EnumSet.of(ShoppingStatus.ACCEPTED, ShoppingStatus.ORDERED)).stream()
                .filter(item -> item.getStatus() == ShoppingStatus.ACCEPTED || draftIds.contains(item.getOrderId()))
                .toList();
    }

    private List<ShoppingItem> itemsToOrder(AuthUser user) {
        if (user.role() == Role.OWNER) {
            return listedItems(user.householdId(), Set.of());
        }
        return shopping.findByStatuses(user.householdId(), EnumSet.of(ShoppingStatus.PROPOSED, ShoppingStatus.ACCEPTED));
    }

    private List<Need> needsFrom(List<ShoppingItem> listed) {
        return listed.stream().map(item -> new Need(item.getProduct(), item.getQuantity(), Set.of(),
                "On the list from " + item.getAddedBy() + (item.getNote() == null ? "" : " (" + item.getNote() + ")") + ".",
                2)).toList();
    }

    private static List<Need> merge(Collection<Need> needs) {
        Map<UUID, Need> byProduct = new LinkedHashMap<>();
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

    private void absorb(PurchaseOrder draft) {
        shopping.findByOrderId(draft.getId()).forEach(ShoppingItem::returnToList);
        notifications.deleteAll(notifications.findByHouseholdIdAndOrderId(draft.getHouseholdId(), draft.getId()));
        journal.audit(draft.getHouseholdId(), Constants.SYSTEM_ACTOR, "Draft merged",
                "Draft #" + TextUtils.orderCode(draft.getId()) + " is merged into a new order so that only one delivery is paid.", draft.getId());
        orders.delete(draft);
    }

    private List<UUID> create(Policy policy, List<Need> needs, List<ShoppingItem> listed, OrderOrigin origin,
                              BigDecimal maxTotal, Merchant chosen, String actor, boolean notifyApproval) {
        UUID householdId = policy.getHouseholdId();
        List<Offer> available = offersFor(needs);
        List<Merchant> allowed = chosen == null ? allowedMerchants(policy) : List.of(chosen);
        List<Need> remaining = new ArrayList<>(needs);
        BigDecimal budgetLeft = maxTotal;
        List<UUID> created = new ArrayList<>();

        while (!remaining.isEmpty()) {
            List<Quote> ranked = budgetLeft == null
                    ? planner.quotes(remaining, available, allowed)
                    : planner.quotesWithin(remaining, available, allowed, budgetLeft);
            if (ranked.isEmpty() || !ranked.get(0).canOrder()) {
                break;
            }
            Quote quote = ranked.get(0);
            String choice = origin == OrderOrigin.AUTO ? null
                    : chosen != null ? "Shop chosen by " + actor + "."
                    : BasketPlanner.explain(ranked, budgetLeft != null);
            PurchaseOrder order = save(policy, quote, origin, choice, actor, notifyApproval);
            created.add(order.getId());
            Set<UUID> covered = quote.picks().stream().map(pick -> pick.need().product().getId())
                    .collect(Collectors.toSet());
            listed.stream().filter(item -> covered.contains(item.getProduct().getId())).forEach(item -> {
                item.setStatus(ShoppingStatus.ORDERED);
                item.setOrderId(order.getId());
            });
            remaining.removeIf(need -> covered.contains(need.product().getId()));
            if (budgetLeft != null) {
                budgetLeft = budgetLeft.subtract(quote.total());
            }
            if (chosen != null) {
                break;
            }
        }
        if (maxTotal == null && chosen == null) {
            reportUnavailable(householdId, remaining);
        }
        return created;
    }

    private void reportUnavailable(UUID householdId, List<Need> remaining) {
        for (Need need : remaining) {
            journal.notifyOnce(householdId, NotificationType.STOCK,
                    "\"" + need.product().getName() + "\" cannot be ordered",
                    need.reason() + " No allowed merchant has a suitable offer. Check the brands in the rule or buy the product yourself.",
                    "unavailable-" + need.product().getId() + "-" + LocalDate.now(clock));
        }
    }

    private PurchaseOrder save(Policy policy, Quote quote, OrderOrigin origin, String choice, String actor,
                               boolean notifyApproval) {
        UUID householdId = policy.getHouseholdId();
        PurchaseOrder order = new PurchaseOrder();
        order.setHouseholdId(householdId);
        order.setMerchant(quote.merchant());
        order.setOrigin(origin);
        order.setCreatedBy(origin == OrderOrigin.MANUAL ? actor : null);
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
            line.setReason(TextUtils.limit(pick.need().reason(), 300));
            order.addLine(line);
        }
        order.setTriggerNote(TextUtils.limit(quote.picks().stream()
                .map(pick -> pick.need().product().getName()).collect(Collectors.joining(", ")), 400));
        decider.decide(order, policy);
        if (choice != null) {
            order.setDecisionNote(TextUtils.limit(order.getDecisionNote() + " " + choice, 400));
        }
        orders.save(order);

        String summary = order.getTriggerNote() + " from " + quote.merchant().getName() + ", " + TextUtils.money(order.getTotal());
        journal.audit(householdId, actor, "Order created", summary + ". " + order.getDecisionNote(), order.getId());
        if (order.getStatus() == OrderStatus.SCHEDULED && policy.getReviewWindowMinutes() > 0) {
            journal.notify(householdId, NotificationType.SCHEDULED, "Order #" + TextUtils.orderCode(order.getId()) + " will proceed on its own",
                    summary + ". You can change or stop it within " + policy.getReviewWindowMinutes() + " min.",
                    order.getId());
        } else if (order.getStatus() == OrderStatus.AWAITING_APPROVAL && notifyApproval) {
            journal.notify(householdId, NotificationType.APPROVAL, "Order #" + TextUtils.orderCode(order.getId()) + " is waiting for approval",
                    (origin == OrderOrigin.MANUAL ? "Requested by " + actor + ". " : "") + summary + ". "
                            + order.getDecisionNote(), order.getId());
        }
        return order;
    }

    private Policy policy(UUID householdId) {
        return policies.findByHouseholdId(householdId).orElseThrow(() -> new PolicyNotFoundException(ExceptionMessages.Policy.policyNotFound()));
    }

    private List<Merchant> allowedMerchants(Policy policy) {
        Set<UUID> allowed = new HashSet<>(policy.getAllowedMerchantIds());
        return merchants.findAll().stream().filter(merchant -> allowed.contains(merchant.getId())).toList();
    }

    private List<Offer> offersFor(List<Need> needs) {
        return needs.isEmpty() ? List.of()
                : offers.findForProducts(needs.stream().map(need -> need.product().getId()).toList());
    }
}
