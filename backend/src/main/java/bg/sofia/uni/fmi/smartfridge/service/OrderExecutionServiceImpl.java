package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.order.InvalidOrderStateException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderExecutionException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OutOfStockException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.repository.OfferRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ShoppingItemRepository;
import bg.sofia.uni.fmi.smartfridge.repository.StockRuleRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderDecisionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PaymentService;
import bg.sofia.uni.fmi.smartfridge.utils.Constants;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class OrderExecutionServiceImpl implements OrderExecutionService {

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
    private final OrderDecisionService decider;
    private final JournalService journal;
    private final Clock clock;

    public OrderExecutionServiceImpl(HouseholdGuard guard, PurchaseOrderRepository orders, PolicyRepository policies,
                                     OfferRepository offers, ShoppingItemRepository shopping, StockRuleRepository rules,
                                     PaymentService payments, FridgeService fridge, OrderDecisionService decider, JournalService journal,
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

    @Override
    public void place(UUID householdId, UUID orderId, String actor, boolean automatic) {
        guard.lock(householdId);
        PurchaseOrder order = find(householdId, orderId);
        if (PLACED.contains(order.getStatus())) {
            return;
        }
        if (!order.getStatus().isPending()) {
            throw new InvalidOrderStateException(ExceptionMessages.Order.alreadyCancelled(orderId));
        }
        Policy policy = policies.findByHouseholdId(householdId).orElseThrow();

        if (automatic) {
            if (order.getStatus() != OrderStatus.SCHEDULED) {
                return;
            }
            decider.decide(order, policy);
            if (order.getStatus() != OrderStatus.SCHEDULED) {
                journal.audit(householdId, Constants.SYSTEM_ACTOR, "Automatic payment stopped", order.getDecisionNote(), orderId);
                journal.notify(householdId, NotificationType.APPROVAL, "Order #" + TextUtils.orderCode(orderId) + " is waiting for approval",
                        "The rules no longer allow it to proceed on its own. " + order.getDecisionNote(), orderId);
                return;
            }
        }

        order.getLines().stream().sorted(Comparator.comparing(line -> line.getOffer().getId())).forEach(line -> {
            if (offers.takeStock(line.getOffer().getId(), line.getPacks()) == 0) {
                throw new OutOfStockException(ExceptionMessages.Order.outOfStock(order.getMerchant().getName(),
                        line.getProduct().getName(), line.getBrand()));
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
                TextUtils.money(order.getTotal()) + " for " + order.getMerchant().getName() + ". " + order.getDecisionNote(), orderId);
        journal.notify(householdId, NotificationType.PAYMENT, "Order #" + TextUtils.orderCode(orderId) + " has been sent to "
                + order.getMerchant().getName(), TextUtils.money(order.getTotal()) + how, orderId);
        warnAboutBudget(order, policy);

        if (policy.isInstantDelivery()) {
            receive(order, Map.of(), actor);
        }
    }

    @Override
    public void deliver(AuthUser user, UUID orderId, Map<UUID, Integer> deliveredPacks) {
        guard.lock(user.householdId());
        PurchaseOrder order = find(user.householdId(), orderId);
        if (order.getStatus() == OrderStatus.DELIVERED) {
            return;
        }
        if (!order.getStatus().isInTransit()) {
            throw new InvalidOrderStateException(ExceptionMessages.Order.notPaid());
        }
        receive(order, deliveredPacks, user.name());
    }

    private void receive(PurchaseOrder order, Map<UUID, Integer> deliveredPacks, String actor) {
        BigDecimal charged = BigDecimal.ZERO;
        boolean partial = false;
        for (OrderLine line : order.getLines()) {
            int delivered = deliveredPacks.getOrDefault(line.getId(), line.getPacks());
            if (delivered < 0 || delivered > line.getPacks()) {
                throw new InvalidRequestException(ExceptionMessages.Order.invalidDeliveredPacks(
                        line.getProduct().getName(), line.getPacks()));
            }
            line.setDeliveredPacks(delivered);
            partial |= delivered < line.getPacks();
            if (delivered > 0) {
                charged = charged.add(line.getPackPrice().multiply(BigDecimal.valueOf(delivered)));
                fridge.store(order.getHouseholdId(), line.getProduct(),
                        line.getPackSize().multiply(BigDecimal.valueOf(delivered)), line.getBrand(), null,
                        EventType.DELIVERED, actor, "Order #" + TextUtils.orderCode(order.getId()));
            }
        }
        if (charged.signum() > 0) {
            charged = charged.add(order.getDeliveryFee());
        }
        payments.capture(order, charged);
        order.setChargedTotal(charged);
        order.setStatus(OrderStatus.DELIVERED);
        order.setDeliveredAt(clock.instant());
        order.setReceiptNumber("SF-%d-%s".formatted(LocalDate.now(clock).getYear(),
                order.getId().toString().substring(24).toUpperCase(Locale.ROOT)));
        shopping.deleteAll(shopping.findByOrderId(order.getId()));

        String detail = "Charged " + TextUtils.money(charged) + (partial
                ? " for what was actually delivered instead of " + TextUtils.money(order.getTotal()) : "")
                + ". Receipt " + order.getReceiptNumber() + ".";
        journal.audit(order.getHouseholdId(), actor, "Delivery received", detail, order.getId());
        journal.notify(order.getHouseholdId(), NotificationType.DELIVERY, "Order #" + TextUtils.orderCode(order.getId()) + " has been delivered",
                detail, order.getId());
    }

    @Override
    public void cancel(AuthUser user, UUID orderId, int snoozeDays) {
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
            throw new InvalidOrderStateException(ExceptionMessages.Order.alreadySent());
        }
        close(order, snoozeDays);
        journal.audit(user.householdId(), user.name(), "Order cancelled", "The products will not be ordered automatically for "
                + (snoozeDays == 1 ? "1 day." : snoozeDays + " days."), orderId);
    }

    @Override
    public void recordFailure(UUID householdId, UUID orderId, OrderExecutionException failure) {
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
            title = "Order #" + TextUtils.orderCode(orderId) + " needs to be changed";
            next = " Reduce the quantity or remove the product.";
        } else {
            Policy policy = policies.findByHouseholdId(householdId).orElseThrow();
            order.setPaymentAttempts(order.getPaymentAttempts() + 1);
            payments.recordDecline(order, policy.getPaymentType(), failure.getMessage());
            title = "Payment for order #" + TextUtils.orderCode(orderId) + " was declined";
            if (order.getPaymentAttempts() >= Constants.MAX_PAYMENT_ATTEMPTS) {
                close(order, 1);
                next = " After " + Constants.MAX_PAYMENT_ATTEMPTS + " failed attempts the order was cancelled.";
            } else {
                order.setStatus(OrderStatus.PAYMENT_FAILED);
                next = " Attempt " + order.getPaymentAttempts() + " of " + Constants.MAX_PAYMENT_ATTEMPTS
                        + ". Top up the wallet or change the payment method and try again.";
            }
        }
        journal.audit(householdId, Constants.SYSTEM_ACTOR, "Execution failed", failure.getMessage() + next, orderId);
        journal.notify(householdId, NotificationType.ERROR, title, failure.getMessage() + next, orderId);
    }

    @Override
    public void refund(AuthUser user, UUID orderId, Map<UUID, Integer> packs, String reason, String requestId) {
        user.requireOwner();
        guard.lock(user.householdId());
        PurchaseOrder order = find(user.householdId(), orderId);
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new InvalidOrderStateException(ExceptionMessages.Order.refundNotDelivered());
        }
        if (payments.isRefunded(order, requestId)) {
            return;
        }
        BigDecimal amount = BigDecimal.ZERO;
        for (OrderLine line : order.getLines()) {
            int count = packs.getOrDefault(line.getId(), 0);
            int left = line.getDeliveredPacks() - line.getRefundedPacks();
            if (count < 0 || count > left) {
                throw new InvalidRequestException(ExceptionMessages.Order.tooManyReturned(line.getProduct().getName(),
                        left));
            }
            line.setRefundedPacks(line.getRefundedPacks() + count);
            amount = amount.add(line.getPackPrice().multiply(BigDecimal.valueOf(count)));
        }
        if (amount.signum() == 0) {
            throw new InvalidRequestException(ExceptionMessages.Order.nothingToRefund());
        }
        payments.refund(order, amount, requestId);
        order.setRefundedTotal(order.getRefundedTotal().add(amount));
        journal.audit(user.householdId(), user.name(), "Refund", TextUtils.money(amount) + ". Reason: " + reason, orderId);
        journal.notify(user.householdId(), NotificationType.PAYMENT, "Refunded " + TextUtils.money(amount),
                "For order #" + TextUtils.orderCode(orderId) + ": " + reason, orderId);
    }

    @Override
    public void ship(UUID householdId, UUID orderId) {
        guard.lock(householdId);
        PurchaseOrder order = find(householdId, orderId);
        if (order.getStatus() == OrderStatus.PAID) {
            order.setStatus(OrderStatus.SHIPPED);
            order.setShippedAt(clock.instant());
            journal.audit(householdId, order.getMerchant().getName(), "Shipment sent", "The order is on its way to you.", orderId);
            journal.notify(householdId, NotificationType.DELIVERY, "Order #" + TextUtils.orderCode(orderId) + " is on its way to you",
                    order.getMerchant().getName() + " has sent it. Confirm when you receive it.", orderId);
        }
    }

    private void close(PurchaseOrder order, int snoozeDays) {
        order.setStatus(OrderStatus.CANCELLED);
        order.setClosedAt(clock.instant());
        order.setReviewUntil(null);
        shopping.findByOrderId(order.getId()).forEach(ShoppingItem::returnToList);
        for (OrderLine line : order.getLines()) {
            snooze(order.getHouseholdId(), line, snoozeDays);
        }
    }

    @Override
    public void snooze(UUID householdId, OrderLine line, int days) {
        rules.findByProduct(householdId, line.getProduct().getId()).filter(StockRule::isAutomatic)
                .ifPresent(rule -> rule.setSnoozedUntil(clock.instant().plus(Duration.ofDays(days))));
    }

    private void warnAboutBudget(PurchaseOrder order, Policy policy) {
        BigDecimal spent = decider.spentThisMonth(order.getHouseholdId());
        BigDecimal threshold = policy.getMonthlyBudget().multiply(new BigDecimal("0.8"));
        if (policy.getMonthlyBudget().signum() > 0 && spent.compareTo(threshold) >= 0) {
            LocalDate today = LocalDate.now(clock);
            journal.notifyOnce(order.getHouseholdId(), NotificationType.BUDGET, "You have passed 80% of the monthly budget",
                    "Spent and held: " + TextUtils.money(spent) + " of " + TextUtils.money(policy.getMonthlyBudget()) + ".",
                    "budget-80-" + today.getYear() + "-" + today.getMonthValue());
        }
    }

    private PurchaseOrder find(UUID householdId, UUID orderId) {
        return orders.findByIdAndHouseholdId(orderId, householdId)
                .orElseThrow(() -> new OrderNotFoundException(ExceptionMessages.Order.orderNotFound()));
    }
}
