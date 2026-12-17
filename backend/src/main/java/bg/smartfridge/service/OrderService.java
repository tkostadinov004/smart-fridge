package bg.smartfridge.service;

import bg.smartfridge.domain.OrderCheck;
import bg.smartfridge.domain.OrderLine;
import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.domain.Policy;
import bg.smartfridge.domain.PurchaseOrder;
import bg.smartfridge.domain.ShoppingStatus;
import bg.smartfridge.repo.PaymentRepository;
import bg.smartfridge.repo.PolicyRepository;
import bg.smartfridge.repo.PurchaseOrderRepository;
import bg.smartfridge.repo.ShoppingItemRepository;
import bg.smartfridge.security.AuthUser;
import bg.smartfridge.web.Views;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Преглед и редакция на поръчки, преди да са платени. */
@Service
public class OrderService {

    private final HouseholdGuard guard;
    private final PurchaseOrderRepository orders;
    private final PaymentRepository payments;
    private final PolicyRepository policies;
    private final ShoppingItemRepository shopping;
    private final OrderDecider decider;
    private final OrderExecutor executor;
    private final JournalService journal;

    public OrderService(HouseholdGuard guard, PurchaseOrderRepository orders, PaymentRepository payments,
                        PolicyRepository policies, ShoppingItemRepository shopping, OrderDecider decider,
                        OrderExecutor executor, JournalService journal) {
        this.guard = guard;
        this.orders = orders;
        this.payments = payments;
        this.policies = policies;
        this.shopping = shopping;
        this.decider = decider;
        this.executor = executor;
        this.journal = journal;
    }

    @Transactional(readOnly = true)
    public List<Views.OrderSummary> list(Long householdId) {
        return orders.findByHousehold(householdId).stream().map(OrderService::summary).toList();
    }

    @Transactional(readOnly = true)
    public Views.OrderView get(Long householdId, Long orderId) {
        PurchaseOrder order = find(householdId, orderId);
        List<Views.LineView> lines = order.getLines().stream().map(line -> new Views.LineView(line.getId(),
                line.getProduct().getId(), line.getProduct().getName(), line.getProduct().getUnit(), line.getBrand(),
                line.getPackSize(), line.getPackPrice(), line.getPacks(), line.getDeliveredPacks(),
                line.getRefundedPacks(), line.getReason())).toList();
        List<Views.CheckView> checks = order.getChecks().stream()
                // Нарушените правила са първи, останалите са в реда, в който се проверяват.
                .sorted(Comparator.comparing(OrderCheck::isPassed).thenComparing(OrderCheck::getCode))
                .map(check -> new Views.CheckView(check.getCode(), check.isPassed(), check.getMessage())).toList();
        return new Views.OrderView(summary(order), order.getDecisionNote(), order.getFailureNote(),
                order.getPaymentAttempts(), order.getApprovedBy(), order.getReceiptNumber(), order.getSubtotal(),
                order.getDeliveryFee(), order.getMerchant().getDeliveryHours(), order.getPlacedAt(), order.getShippedAt(),
                order.getClosedAt(), lines, checks,
                payments.findByOrderIdOrderById(orderId).stream().map(ReportService::paymentView).toList());
    }

    /**
     * Променя броя опаковки. 0 маха реда. Правилата се проверяват наново, така че поръчка, която е щяла да тръгне сама,
     * може да премине към чакане на одобрение.
     */
    @Transactional
    public void edit(AuthUser user, Long orderId, Map<Long, Integer> packs) {
        user.requireOwner();
        guard.lock(user.householdId());
        PurchaseOrder order = find(user.householdId(), orderId);
        if (!order.getStatus().isPending()) {
            throw BusinessException.conflict("Поръчката вече е платена и не може да се променя.");
        }
        for (OrderLine line : new ArrayList<>(order.getLines())) {
            int count = packs.getOrDefault(line.getId(), line.getPacks());
            if (count == 0) {
                order.getLines().remove(line);
                executor.snooze(user.householdId(), line, 1);
                shopping.findByOrderId(orderId).stream()
                        .filter(item -> item.getProduct().getId().equals(line.getProduct().getId()))
                        .forEach(item -> {
                            item.setStatus(ShoppingStatus.ACCEPTED);
                            item.setOrderId(null);
                        });
            } else {
                line.setPacks(count);
            }
        }
        if (order.getLines().isEmpty()) {
            throw BusinessException.invalid("Поръчката трябва да има поне един продукт. Ако не я искате, откажете я.");
        }
        BigDecimal subtotal = order.getLines().stream().map(OrderLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (subtotal.compareTo(order.getMerchant().getMinOrder()) < 0) {
            throw BusinessException.invalid("Минималната поръчка при " + order.getMerchant().getName() + " е "
                    + Texts.money(order.getMerchant().getMinOrder()) + ".");
        }
        order.setSubtotal(subtotal);
        order.setDeliveryFee(BasketPlanner.deliveryFee(order.getMerchant(), subtotal));
        order.setTotal(subtotal.add(order.getDeliveryFee()));
        order.setEdited(true);
        boolean wasScheduled = order.getStatus() == OrderStatus.SCHEDULED;
        Instant reviewUntil = order.getReviewUntil();
        Policy policy = policies.findByHouseholdId(user.householdId()).orElseThrow();
        decider.decide(order, policy);
        if (order.getStatus() == OrderStatus.SCHEDULED) {
            if (wasScheduled) {
                order.setReviewUntil(reviewUntil);
            } else {
                // Който е чакал човек, продължава да чака човек.
                order.setStatus(OrderStatus.AWAITING_APPROVAL);
                order.setReviewUntil(null);
                order.setDecisionNote("Променена от " + user.name() + ". Плаща се след одобрение.");
            }
        }
        order.setFailureNote(null);
        journal.audit(user.householdId(), user.name(), "Променена поръчка",
                "Нова сума: " + Texts.money(order.getTotal()) + ".", orderId);
    }

    private static Views.OrderSummary summary(PurchaseOrder order) {
        return new Views.OrderSummary(order.getId(), order.getStatus(), order.getOrigin(), order.getMerchant().getName(),
                order.getTriggerNote(), order.getTotal(), order.getChargedTotal(), order.getRefundedTotal(),
                order.getPaymentType(), order.getCreatedAt(), order.getReviewUntil(), order.getDeliveredAt());
    }

    private PurchaseOrder find(Long householdId, Long orderId) {
        return orders.findByIdAndHouseholdId(orderId, householdId)
                .orElseThrow(() -> BusinessException.notFound("Поръчката"));
    }
}
