package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderSummaryDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.order.InvalidOrderStateException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.order.CheckCode;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderCheck;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;
import bg.sofia.uni.fmi.smartfridge.repository.PaymentRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ShoppingItemRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderDecisionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.butter;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.offer;
import static bg.sofia.uni.fmi.smartfridge.TestData.order;
import static bg.sofia.uni.fmi.smartfridge.TestData.orderLine;
import static bg.sofia.uni.fmi.smartfridge.TestData.policy;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OrderServiceImplTests {
    private static final Instant REVIEW_UNTIL = NOW.plus(Duration.ofHours(1));

    @Mock
    private HouseholdGuard guard;
    @Mock
    private PurchaseOrderRepository orders;
    @Mock
    private PaymentRepository payments;
    @Mock
    private PolicyRepository policies;
    @Mock
    private ShoppingItemRepository shopping;
    @Mock
    private OrderDecisionService decider;
    @Mock
    private OrderExecutionService executor;
    @Mock
    private JournalService journal;

    @InjectMocks
    private OrderServiceImpl service;

    private Merchant shop;
    private OrderLine milkLine;
    private OrderLine butterLine;
    private PurchaseOrder order;

    @BeforeEach
    void setUp() {
        shop = shop();
        milkLine = orderLine(uuid(1), offer(uuid(1), shop, milk(), "A", "1", "2", 10), 2);
        butterLine = orderLine(uuid(2), offer(uuid(2), shop, butter(), "B", "1", "5", 10), 1);
        order = order(ORDER_ID, shop, OrderStatus.SCHEDULED, milkLine, butterLine);
        order.setReviewUntil(REVIEW_UNTIL);
    }

    @Test
    void testList_ReturnsSummaries() {
        when(orders.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of(order));

        List<OrderSummaryDTO> result = service.list(HOUSEHOLD_ID);

        assertEquals(List.of(OrderSummaryDTO.from(order)), result);
    }

    @Test
    void testGet_ThrowsOnUnknownOrder() {
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(HOUSEHOLD_ID, ORDER_ID))
                .hasMessage(ExceptionMessages.Order.orderNotFound())
                .isExactlyInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void testGet_ListsFailedChecksFirst() {
        order.addCheck(check(CheckCode.MERCHANT, true));
        order.addCheck(check(CheckCode.ORDER_LIMIT, false));
        order.addCheck(check(CheckCode.CATEGORY, false));
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(order));
        when(payments.findByOrderIdOrderById(ORDER_ID)).thenReturn(List.of());

        OrderDetailsDTO result = service.get(HOUSEHOLD_ID, ORDER_ID);

        assertEquals(List.of(CheckCode.CATEGORY, CheckCode.ORDER_LIMIT, CheckCode.MERCHANT),
                result.checks().stream().map(check -> check.code()).toList());
        assertEquals(2, result.lines().size());
        assertEquals(ORDER_ID, result.summary().id());
    }

    @Test
    void testEdit_ThrowsForMember() {
        assertThatThrownBy(() -> service.edit(MEMBER, ORDER_ID, Map.of()))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);

        verifyNoInteractions(orders);
    }

    @Test
    void testEdit_ThrowsWhenOrderIsPaid() {
        order.setStatus(OrderStatus.PAID);
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.edit(OWNER, ORDER_ID, Map.of(uuid(1), 3)))
                .hasMessage(ExceptionMessages.Order.alreadyPaid())
                .isExactlyInstanceOf(InvalidOrderStateException.class);

        assertEquals(2, milkLine.getPacks());
    }

    @Test
    void testEdit_ThrowsWhenOrderBecomesEmpty() {
        ShoppingItem listed = new ShoppingItem();
        listed.setProduct(milkLine.getProduct());
        listed.setStatus(ShoppingStatus.ORDERED);
        listed.setOrderId(ORDER_ID);
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(order));
        when(shopping.findByOrderId(ORDER_ID)).thenReturn(List.of(listed));

        assertThatThrownBy(() -> service.edit(OWNER, ORDER_ID, Map.of(uuid(1), 0, uuid(2), 0)))
                .hasMessage(ExceptionMessages.Order.emptyOrder())
                .isExactlyInstanceOf(InvalidRequestException.class);

        verify(executor, times(1)).snooze(HOUSEHOLD_ID, milkLine, 1);
        verify(executor, times(1)).snooze(HOUSEHOLD_ID, butterLine, 1);
        assertEquals(ShoppingStatus.ACCEPTED, listed.getStatus());
        assertNull(listed.getOrderId());
        verify(decider, never()).decide(any(), any());
    }

    @Test
    void testEdit_ThrowsWhenBelowMerchantMinimum() {
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.edit(OWNER, ORDER_ID, Map.of(uuid(2), 0)))
                .hasMessage(ExceptionMessages.Order.belowMinimum("Shop", "5,00 €"))
                .isExactlyInstanceOf(InvalidRequestException.class);
    }

    @Test
    void testEdit_RecalculatesTotalsAndKeepsReviewTimeOfScheduledOrder() {
        order.setFailureNote("failure");
        Policy policy = policy();
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(order));
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        doAnswer(a -> {
            order.setStatus(OrderStatus.SCHEDULED);
            order.setReviewUntil(NOW.plus(Duration.ofHours(2)));
            return null;
        }).when(decider).decide(order, policy);

        service.edit(OWNER, ORDER_ID, Map.of(uuid(1), 3));

        assertEquals(3, milkLine.getPacks());
        assertEquals(1, butterLine.getPacks());
        assertThat(order.getSubtotal()).isEqualByComparingTo("11");
        assertThat(order.getDeliveryFee()).isEqualByComparingTo("3");
        assertThat(order.getTotal()).isEqualByComparingTo("14");
        assertTrue(order.isEdited());
        assertEquals(OrderStatus.SCHEDULED, order.getStatus());
        assertEquals(REVIEW_UNTIL, order.getReviewUntil());
        assertNull(order.getFailureNote());
        verify(guard, times(1)).lock(HOUSEHOLD_ID);
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Order changed", "New total: 14,00 €.", ORDER_ID);
    }

    @Test
    void testEdit_OrderWaitingForApprovalKeepsWaiting() {
        order.setStatus(OrderStatus.AWAITING_APPROVAL);
        order.setReviewUntil(null);
        Policy policy = policy();
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(order));
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        doAnswer(a -> {
            order.setStatus(OrderStatus.SCHEDULED);
            order.setReviewUntil(NOW.plus(Duration.ofHours(2)));
            return null;
        }).when(decider).decide(order, policy);

        service.edit(OWNER, ORDER_ID, Map.of());

        assertEquals(OrderStatus.AWAITING_APPROVAL, order.getStatus());
        assertNull(order.getReviewUntil());
        assertEquals("Changed by Owner. Paid after approval.", order.getDecisionNote());
    }

    @Test
    void testEdit_KeepsDecisionWhenRulesNoLongerPass() {
        Policy policy = policy();
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(order));
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        doAnswer(a -> {
            order.setStatus(OrderStatus.AWAITING_APPROVAL);
            order.setReviewUntil(null);
            order.setDecisionNote("over the limit");
            return null;
        }).when(decider).decide(order, policy);

        service.edit(OWNER, ORDER_ID, Map.of(uuid(1), 20));

        assertEquals(OrderStatus.AWAITING_APPROVAL, order.getStatus());
        assertNull(order.getReviewUntil());
        assertEquals("over the limit", order.getDecisionNote());
        assertThat(order.getDeliveryFee()).isEqualByComparingTo("0");
    }

    private static OrderCheck check(CheckCode code, boolean passed) {
        OrderCheck check = new OrderCheck();
        check.setCode(code);
        check.setPassed(passed);
        check.setMessage(code.name());
        return check;
    }
}
