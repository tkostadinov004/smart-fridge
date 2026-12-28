package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderCheckDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderLineDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderSummaryDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.PaymentDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.order.InvalidOrderStateException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderCheck;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;
import bg.sofia.uni.fmi.smartfridge.repository.PaymentRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ShoppingItemRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderDecisionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderService;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class OrderServiceImpl implements OrderService {

    private final HouseholdGuard guard;
    private final PurchaseOrderRepository orders;
    private final PaymentRepository payments;
    private final PolicyRepository policies;
    private final ShoppingItemRepository shopping;
    private final OrderDecisionService decider;
    private final OrderExecutionService executor;
    private final JournalService journal;

    public OrderServiceImpl(HouseholdGuard guard, PurchaseOrderRepository orders, PaymentRepository payments,
                            PolicyRepository policies, ShoppingItemRepository shopping, OrderDecisionService decider,
                            OrderExecutionService executor, JournalService journal) {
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
    @Override
    public List<OrderSummaryDTO> list(Long householdId) {
        return orders.findByHousehold(householdId).stream().map(OrderSummaryDTO::from).toList();
    }

    @Transactional(readOnly = true)
    @Override
    public OrderDetailsDTO get(Long householdId, Long orderId) {
        PurchaseOrder order = find(householdId, orderId);
        List<OrderLineDTO> lines = order.getLines().stream().map(OrderLineDTO::from).toList();
        List<OrderCheckDTO> checks = order.getChecks().stream()
                .sorted(Comparator.comparing(OrderCheck::isPassed).thenComparing(OrderCheck::getCode))
                .map(OrderCheckDTO::from).toList();
        return new OrderDetailsDTO(OrderSummaryDTO.from(order), order.getDecisionNote(), order.getFailureNote(),
                order.getPaymentAttempts(), order.getApprovedBy(), order.getReceiptNumber(), order.getSubtotal(),
                order.getDeliveryFee(), order.getMerchant().getDeliveryHours(), order.getPlacedAt(), order.getShippedAt(),
                order.getClosedAt(), lines, checks,
                payments.findByOrderIdOrderById(orderId).stream().map(PaymentDetailsDTO::from).toList());
    }

    @Transactional
    @Override
    public void edit(AuthUser user, Long orderId, Map<Long, Integer> packs) {
        user.requireOwner();
        guard.lock(user.householdId());
        PurchaseOrder order = find(user.householdId(), orderId);
        if (!order.getStatus().isPending()) {
            throw new InvalidOrderStateException(ExceptionMessages.Order.alreadyPaid());
        }
        for (OrderLine line : new ArrayList<>(order.getLines())) {
            int count = packs.getOrDefault(line.getId(), line.getPacks());
            if (count < 0) {
                throw new InvalidRequestException(ExceptionMessages.Order.invalidPackCount());
            }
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
            throw new InvalidRequestException(ExceptionMessages.Order.emptyOrder());
        }
        BigDecimal subtotal = order.getLines().stream().map(OrderLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (subtotal.compareTo(order.getMerchant().getMinOrder()) < 0) {
            throw new InvalidRequestException(ExceptionMessages.Order.belowMinimum(order.getMerchant().getName(),
                    TextUtils.money(order.getMerchant().getMinOrder())));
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
                order.setStatus(OrderStatus.AWAITING_APPROVAL);
                order.setReviewUntil(null);
                order.setDecisionNote("Changed by " + user.name() + ". Paid after approval.");
            }
        }
        order.setFailureNote(null);
        journal.audit(user.householdId(), user.name(), "Order changed",
                "New total: " + TextUtils.money(order.getTotal()) + ".", orderId);
    }

    private PurchaseOrder find(Long householdId, Long orderId) {
        return orders.findByIdAndHouseholdId(orderId, householdId)
                .orElseThrow(() -> new OrderNotFoundException(ExceptionMessages.Order.orderNotFound()));
    }
}
