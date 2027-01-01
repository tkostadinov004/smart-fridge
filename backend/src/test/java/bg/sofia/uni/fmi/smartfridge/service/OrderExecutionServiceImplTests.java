package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.order.InvalidOrderStateException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OutOfStockException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;
import bg.sofia.uni.fmi.smartfridge.repository.OfferRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ShoppingItemRepository;
import bg.sofia.uni.fmi.smartfridge.repository.StockRuleRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderDecisionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PaymentService;
import bg.sofia.uni.fmi.smartfridge.utils.Constants;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.BUTTER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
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
import static bg.sofia.uni.fmi.smartfridge.TestData.stockRule;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OrderExecutionServiceImplTests {
    @Mock
    private HouseholdGuard guard;
    @Mock
    private PurchaseOrderRepository orders;
    @Mock
    private PolicyRepository policies;
    @Mock
    private OfferRepository offers;
    @Mock
    private ShoppingItemRepository shopping;
    @Mock
    private StockRuleRepository rules;
    @Mock
    private PaymentService payments;
    @Mock
    private FridgeService fridge;
    @Mock
    private OrderDecisionService decider;
    @Mock
    private JournalService journal;

    private OrderExecutionServiceImpl service;

    private Merchant shop;
    private OrderLine milkLine;
    private OrderLine butterLine;
    private PurchaseOrder order;
    private Policy policy;

    @BeforeEach
    void setUp() {
        service = new OrderExecutionServiceImpl(guard, orders, policies, offers, shopping, rules, payments, fridge,
                decider, journal, CLOCK);
        shop = shop();
        milkLine = orderLine(uuid(1), offer(uuid(1), shop, milk(), "A", "1", "2", 10), 2);
        butterLine = orderLine(uuid(2), offer(uuid(2), shop, butter(), "B", "1", "5", 10), 1);
        order = order(ORDER_ID, shop, OrderStatus.AWAITING_APPROVAL, milkLine, butterLine);
        order.setDeliveryFee(new BigDecimal("3"));
        order.setTotal(new BigDecimal("12"));
        order.setDecisionNote("Note.");
        policy = policy();
    }

    @Test
    void testPlace_ThrowsOnUnknownOrder() {
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.place(HOUSEHOLD_ID, ORDER_ID, OWNER.name(), false))
                .hasMessage(ExceptionMessages.Order.orderNotFound())
                .isExactlyInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void testPlace_IgnoresAlreadyPlacedOrder() {
        order.setStatus(OrderStatus.PAID);
        foundOrder();

        service.place(HOUSEHOLD_ID, ORDER_ID, OWNER.name(), false);

        verifyNoInteractions(offers, payments, journal);
    }

    @Test
    void testPlace_ThrowsWhenOrderIsCancelled() {
        order.setStatus(OrderStatus.CANCELLED);
        foundOrder();

        assertThatThrownBy(() -> service.place(HOUSEHOLD_ID, ORDER_ID, OWNER.name(), false))
                .hasMessage(ExceptionMessages.Order.alreadyCancelled(ORDER_ID))
                .isExactlyInstanceOf(InvalidOrderStateException.class);
    }

    @Test
    void testPlace_AutomaticSkipsOrderThatIsNotScheduled() {
        foundOrder();
        foundPolicy();

        service.place(HOUSEHOLD_ID, ORDER_ID, Constants.SYSTEM_ACTOR, true);

        assertEquals(OrderStatus.AWAITING_APPROVAL, order.getStatus());
        verifyNoInteractions(decider, offers, payments);
    }

    @Test
    void testPlace_AutomaticStopsWhenRulesNoLongerPass() {
        order.setStatus(OrderStatus.SCHEDULED);
        foundOrder();
        foundPolicy();
        doAnswer(a -> {
            order.setStatus(OrderStatus.AWAITING_APPROVAL);
            order.setDecisionNote("Over the limit.");
            return null;
        }).when(decider).decide(order, policy);

        service.place(HOUSEHOLD_ID, ORDER_ID, Constants.SYSTEM_ACTOR, true);

        verify(journal, times(1)).audit(HOUSEHOLD_ID, Constants.SYSTEM_ACTOR, "Automatic payment stopped",
                "Over the limit.", ORDER_ID);
        verify(journal, times(1)).notify(HOUSEHOLD_ID, NotificationType.APPROVAL, "Order #00000100 is waiting for approval",
                "The rules no longer allow it to proceed on its own. Over the limit.", ORDER_ID);
        verifyNoInteractions(offers, payments);
    }

    @Test
    void testPlace_ThrowsWhenMerchantIsOutOfStock() {
        foundOrder();
        foundPolicy();
        when(offers.takeStock(uuid(1), 2)).thenReturn(0);

        assertThatThrownBy(() -> service.place(HOUSEHOLD_ID, ORDER_ID, OWNER.name(), false))
                .hasMessage(ExceptionMessages.Order.outOfStock("Shop", "Milk", "A"))
                .isExactlyInstanceOf(OutOfStockException.class);

        verifyNoInteractions(payments);
    }

    @Test
    void testPlace_ApprovedOrderIsPaid() {
        foundOrder();
        foundPolicy();
        when(offers.takeStock(any(UUID.class), anyInt())).thenReturn(1);
        when(decider.spentThisMonth(HOUSEHOLD_ID)).thenReturn(BigDecimal.ZERO);

        service.place(HOUSEHOLD_ID, ORDER_ID, OWNER.name(), false);

        verify(guard, times(1)).lock(HOUSEHOLD_ID);
        verify(offers, times(1)).takeStock(uuid(1), 2);
        verify(offers, times(1)).takeStock(uuid(2), 1);
        verify(payments, times(1)).authorize(order, policy);
        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(NOW, order.getPlacedAt());
        assertEquals(OWNER.name(), order.getApprovedBy());
        assertNull(order.getReviewUntil());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Approved payment",
                "12,00 € for Shop. Note.", ORDER_ID);
        verify(journal, times(1)).notify(HOUSEHOLD_ID, NotificationType.PAYMENT, "Order #00000100 has been sent to Shop",
                "12,00 € are held until delivery.", ORDER_ID);
        verify(journal, never()).notifyOnce(any(UUID.class), any(), anyString(), anyString(), anyString());
        verifyNoInteractions(fridge);
    }

    @Test
    void testPlace_ScheduledOrderIsPaidAutomatically() {
        order.setStatus(OrderStatus.SCHEDULED);
        foundOrder();
        foundPolicy();
        when(offers.takeStock(any(UUID.class), anyInt())).thenReturn(1);
        when(decider.spentThisMonth(HOUSEHOLD_ID)).thenReturn(BigDecimal.ZERO);

        service.place(HOUSEHOLD_ID, ORDER_ID, Constants.SYSTEM_ACTOR, true);

        verify(decider, times(1)).decide(order, policy);
        assertEquals(OrderStatus.PAID, order.getStatus());
        assertNull(order.getApprovedBy());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, Constants.SYSTEM_ACTOR, "Automatic payment",
                "12,00 € for Shop. Note.", ORDER_ID);
    }

    @Test
    void testPlace_WarnsWhenMonthlyBudgetIsAlmostUsed() {
        foundOrder();
        foundPolicy();
        when(offers.takeStock(any(UUID.class), anyInt())).thenReturn(1);
        when(decider.spentThisMonth(HOUSEHOLD_ID)).thenReturn(new BigDecimal("320"));

        service.place(HOUSEHOLD_ID, ORDER_ID, OWNER.name(), false);

        verify(journal, times(1)).notifyOnce(HOUSEHOLD_ID, NotificationType.BUDGET,
                "You have passed 80% of the monthly budget", "Spent and held: 320,00 € of 400,00 €.", "budget-80-2026-3");
    }

    @Test
    void testPlace_InstantDeliveryReceivesOrderImmediately() {
        policy.setInstantDelivery(true);
        foundOrder();
        foundPolicy();
        when(offers.takeStock(any(UUID.class), anyInt())).thenReturn(1);
        when(decider.spentThisMonth(HOUSEHOLD_ID)).thenReturn(BigDecimal.ZERO);

        service.place(HOUSEHOLD_ID, ORDER_ID, OWNER.name(), false);

        assertEquals(OrderStatus.DELIVERED, order.getStatus());
        assertEquals("SF-2026-000000000100", order.getReceiptNumber());
        assertThat(order.getChargedTotal()).isEqualByComparingTo("12");
        verify(fridge, times(2)).store(eq(HOUSEHOLD_ID), any(), any(), anyString(), isNull(), eq(EventType.DELIVERED),
                eq(OWNER.name()), eq("Order #00000100"));
    }

    @Test
    void testDeliver_IgnoresDeliveredOrder() {
        order.setStatus(OrderStatus.DELIVERED);
        foundOrder();

        service.deliver(OWNER, ORDER_ID, Map.of());

        verifyNoInteractions(payments, fridge);
    }

    @Test
    void testDeliver_ThrowsWhenOrderIsNotPaid() {
        foundOrder();

        assertThatThrownBy(() -> service.deliver(OWNER, ORDER_ID, Map.of()))
                .hasMessage(ExceptionMessages.Order.notPaid())
                .isExactlyInstanceOf(InvalidOrderStateException.class);
    }

    @Test
    void testDeliver_ThrowsWhenMorePacksAreDeliveredThanOrdered() {
        order.setStatus(OrderStatus.SHIPPED);
        foundOrder();

        assertThatThrownBy(() -> service.deliver(OWNER, ORDER_ID, Map.of(uuid(1), 3)))
                .hasMessage(ExceptionMessages.Order.invalidDeliveredPacks("Milk", 2))
                .isExactlyInstanceOf(InvalidRequestException.class);

        verifyNoInteractions(payments);
    }

    @Test
    void testDeliver_ChargesOnlyWhatWasDelivered() {
        order.setStatus(OrderStatus.SHIPPED);
        ShoppingItem listed = new ShoppingItem();
        foundOrder();
        when(shopping.findByOrderId(ORDER_ID)).thenReturn(List.of(listed));

        service.deliver(OWNER, ORDER_ID, Map.of(uuid(1), 1, uuid(2), 0));

        assertEquals(1, milkLine.getDeliveredPacks());
        assertEquals(0, butterLine.getDeliveredPacks());
        verify(fridge, times(1)).store(eq(HOUSEHOLD_ID), eq(milkLine.getProduct()),
                argThat(quantity -> quantity.compareTo(BigDecimal.ONE) == 0), eq("A"), isNull(),
                eq(EventType.DELIVERED), eq(OWNER.name()), eq("Order #00000100"));
        verify(fridge, never()).store(any(UUID.class), eq(butterLine.getProduct()), any(), any(), any(), any(), any(), any());
        assertThat(captured()).isEqualByComparingTo("5");
        assertThat(order.getChargedTotal()).isEqualByComparingTo("5");
        assertEquals(OrderStatus.DELIVERED, order.getStatus());
        assertEquals(NOW, order.getDeliveredAt());
        verify(shopping, times(1)).deleteAll(List.of(listed));
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Delivery received",
                "Charged 5,00 € for what was actually delivered instead of 12,00 €. Receipt SF-2026-000000000100.", ORDER_ID);
    }

    @Test
    void testDeliver_ChargesNoDeliveryFeeWhenNothingArrived() {
        order.setStatus(OrderStatus.PAID);
        foundOrder();

        service.deliver(OWNER, ORDER_ID, Map.of(uuid(1), 0, uuid(2), 0));

        assertThat(captured()).isEqualByComparingTo("0");
        verifyNoInteractions(fridge);
    }

    @Test
    void testCancel_ThrowsForMember() {
        assertThatThrownBy(() -> service.cancel(MEMBER, ORDER_ID, 1))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);

        verifyNoInteractions(orders);
    }

    @Test
    void testCancel_IgnoresCancelledOrder() {
        order.setStatus(OrderStatus.CANCELLED);
        foundOrder();

        service.cancel(OWNER, ORDER_ID, 1);

        verifyNoInteractions(payments, journal);
    }

    @Test
    void testCancel_ThrowsWhenOrderIsSent() {
        order.setStatus(OrderStatus.SHIPPED);
        foundOrder();

        assertThatThrownBy(() -> service.cancel(OWNER, ORDER_ID, 1))
                .hasMessage(ExceptionMessages.Order.alreadySent())
                .isExactlyInstanceOf(InvalidOrderStateException.class);
    }

    @Test
    void testCancel_PaidOrderReleasesPaymentAndStock() {
        order.setStatus(OrderStatus.PAID);
        StockRule rule = stockRule(milkLine.getProduct(), "1", RefillMode.UP_TO, "3");
        foundOrder();
        when(rules.findByProduct(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(rule));
        when(rules.findByProduct(HOUSEHOLD_ID, BUTTER_ID)).thenReturn(Optional.empty());

        service.cancel(OWNER, ORDER_ID, 3);

        verify(payments, times(1)).release(order);
        verify(offers, times(1)).returnStock(uuid(1), 2);
        verify(offers, times(1)).returnStock(uuid(2), 1);
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(NOW, order.getClosedAt());
        assertEquals(NOW.plus(Duration.ofDays(3)), rule.getSnoozedUntil());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Order cancelled",
                "The products will not be ordered automatically for 3 days.", ORDER_ID);
    }

    @Test
    void testCancel_PendingOrderReturnsItemsToShoppingList() {
        ShoppingItem listed = new ShoppingItem();
        listed.setStatus(ShoppingStatus.ORDERED);
        listed.setOrderId(ORDER_ID);
        foundOrder();
        when(shopping.findByOrderId(ORDER_ID)).thenReturn(List.of(listed));

        service.cancel(OWNER, ORDER_ID, 1);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(ShoppingStatus.ACCEPTED, listed.getStatus());
        assertNull(listed.getOrderId());
        verifyNoInteractions(payments, offers);
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Order cancelled",
                "The products will not be ordered automatically for 1 day.", ORDER_ID);
    }

    @Test
    void testCancel_ReturnsUnacceptedItemsAsSuggestions() {
        ShoppingItem listed = new ShoppingItem();
        listed.setStatus(ShoppingStatus.ORDERED);
        listed.setSuggested(true);
        listed.setOrderId(ORDER_ID);
        foundOrder();
        when(shopping.findByOrderId(ORDER_ID)).thenReturn(List.of(listed));

        service.cancel(OWNER, ORDER_ID, 1);

        assertEquals(ShoppingStatus.PROPOSED, listed.getStatus());
        assertNull(listed.getOrderId());
    }

    @Test
    void testRecordFailure_IgnoresOrderThatIsNoLongerPending() {
        order.setStatus(OrderStatus.PAID);
        foundOrder();

        service.recordFailure(HOUSEHOLD_ID, ORDER_ID, new OutOfStockException("out"));

        assertEquals(OrderStatus.PAID, order.getStatus());
        verifyNoInteractions(journal);
    }

    @Test
    void testRecordFailure_OutOfStockWaitsForChange() {
        order.setStatus(OrderStatus.SCHEDULED);
        order.setReviewUntil(NOW);
        foundOrder();

        service.recordFailure(HOUSEHOLD_ID, ORDER_ID, new OutOfStockException("No milk."));

        assertEquals(OrderStatus.AWAITING_APPROVAL, order.getStatus());
        assertNull(order.getReviewUntil());
        assertEquals("No milk.", order.getDecisionNote());
        assertEquals("No milk.", order.getFailureNote());
        assertEquals(0, order.getPaymentAttempts());
        verify(journal, times(1)).notify(HOUSEHOLD_ID, NotificationType.ERROR, "Order #00000100 needs to be changed",
                "No milk. Reduce the quantity or remove the product.", ORDER_ID);
        verifyNoInteractions(payments);
    }

    @Test
    void testRecordFailure_DeclinedPaymentCountsAttempt() {
        foundOrder();
        foundPolicy();

        service.recordFailure(HOUSEHOLD_ID, ORDER_ID, new PaymentDeclinedException("Declined."));

        assertEquals(OrderStatus.PAYMENT_FAILED, order.getStatus());
        assertEquals(1, order.getPaymentAttempts());
        verify(payments, times(1)).recordDecline(order, PaymentType.WALLET, "Declined.");
        verify(journal, times(1)).notify(HOUSEHOLD_ID, NotificationType.ERROR, "Payment for order #00000100 was declined",
                "Declined. Attempt 1 of 3. Top up the wallet or change the payment method and try again.", ORDER_ID);
    }

    @Test
    void testRecordFailure_CancelsAfterLastAttempt() {
        order.setStatus(OrderStatus.PAYMENT_FAILED);
        order.setPaymentAttempts(Constants.MAX_PAYMENT_ATTEMPTS - 1);
        foundOrder();
        foundPolicy();

        service.recordFailure(HOUSEHOLD_ID, ORDER_ID, new PaymentDeclinedException("Declined."));

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(Constants.MAX_PAYMENT_ATTEMPTS, order.getPaymentAttempts());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, Constants.SYSTEM_ACTOR, "Execution failed",
                "Declined. After 3 failed attempts the order was cancelled.", ORDER_ID);
    }

    @Test
    void testRefund_ThrowsForMember() {
        assertThatThrownBy(() -> service.refund(MEMBER, ORDER_ID, Map.of(uuid(1), 1), "broken", "r1"))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);
    }

    @Test
    void testRefund_ThrowsWhenOrderIsNotDelivered() {
        order.setStatus(OrderStatus.SHIPPED);
        foundOrder();

        assertThatThrownBy(() -> service.refund(OWNER, ORDER_ID, Map.of(uuid(1), 1), "broken", "r1"))
                .hasMessage(ExceptionMessages.Order.refundNotDelivered())
                .isExactlyInstanceOf(InvalidOrderStateException.class);
    }

    @Test
    void testRefund_IgnoresRepeatedRequest() {
        delivered();
        foundOrder();
        when(payments.isRefunded(order, "r1")).thenReturn(true);

        service.refund(OWNER, ORDER_ID, Map.of(uuid(1), 1), "broken", "r1");

        verify(payments, never()).refund(any(), any(), anyString());
        assertEquals(0, milkLine.getRefundedPacks());
    }

    @Test
    void testRefund_ThrowsWhenTooManyPacksAreReturned() {
        delivered();
        milkLine.setRefundedPacks(1);
        foundOrder();

        assertThatThrownBy(() -> service.refund(OWNER, ORDER_ID, Map.of(uuid(1), 2), "broken", "r1"))
                .hasMessage(ExceptionMessages.Order.tooManyReturned("Milk", 1))
                .isExactlyInstanceOf(InvalidRequestException.class);
    }

    @Test
    void testRefund_ThrowsWhenNothingIsReturned() {
        delivered();
        foundOrder();

        assertThatThrownBy(() -> service.refund(OWNER, ORDER_ID, Map.of(), "broken", "r1"))
                .hasMessage(ExceptionMessages.Order.nothingToRefund())
                .isExactlyInstanceOf(InvalidRequestException.class);

        verify(payments, never()).refund(any(), any(), anyString());
    }

    @Test
    void testRefund_ReturnsMoneyForReturnedPacks() {
        delivered();
        foundOrder();

        service.refund(OWNER, ORDER_ID, Map.of(uuid(1), 1), "broken", "r1");

        ArgumentCaptor<BigDecimal> captor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(payments, times(1)).refund(eq(order), captor.capture(), eq("r1"));
        assertThat(captor.getValue()).isEqualByComparingTo("2");
        assertEquals(1, milkLine.getRefundedPacks());
        assertThat(order.getRefundedTotal()).isEqualByComparingTo("2");
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Refund", "2,00 €. Reason: broken", ORDER_ID);
        verify(journal, times(1)).notify(HOUSEHOLD_ID, NotificationType.PAYMENT, "Refunded 2,00 €",
                "For order #00000100: broken", ORDER_ID);
    }

    @Test
    void testShip_MarksPaidOrderAsShipped() {
        order.setStatus(OrderStatus.PAID);
        foundOrder();

        service.ship(HOUSEHOLD_ID, ORDER_ID);

        assertEquals(OrderStatus.SHIPPED, order.getStatus());
        assertEquals(NOW, order.getShippedAt());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, "Shop", "Shipment sent", "The order is on its way to you.", ORDER_ID);
    }

    @Test
    void testShip_IgnoresOrderThatIsNotPaid() {
        foundOrder();

        service.ship(HOUSEHOLD_ID, ORDER_ID);

        assertEquals(OrderStatus.AWAITING_APPROVAL, order.getStatus());
        verifyNoInteractions(journal);
    }

    @Test
    void testSnooze_IgnoresRuleThatIsNotAutomatic() {
        StockRule rule = stockRule(milkLine.getProduct(), "0", RefillMode.UP_TO, "3");
        when(rules.findByProduct(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(rule));

        service.snooze(HOUSEHOLD_ID, milkLine, 2);

        assertNull(rule.getSnoozedUntil());
    }

    private void foundOrder() {
        when(orders.findByIdAndHouseholdId(ORDER_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(order));
    }

    private void foundPolicy() {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
    }

    private void delivered() {
        order.setStatus(OrderStatus.DELIVERED);
        milkLine.setDeliveredPacks(2);
        butterLine.setDeliveredPacks(1);
    }

    private BigDecimal captured() {
        ArgumentCaptor<BigDecimal> captor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(payments, times(1)).capture(eq(order), captor.capture());
        return captor.getValue();
    }
}
