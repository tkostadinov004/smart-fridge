package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.utils.Constants;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.order;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OrderFlowServiceImplTests {
    @Mock
    private ReplenishmentService replenishment;
    @Mock
    private OrderExecutionService executor;
    @Mock
    private PurchaseOrderRepository orders;

    private OrderFlowServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new OrderFlowServiceImpl(replenishment, executor, orders, CLOCK);
    }

    @Test
    void testCheckStock_DoesNothingWhenNoOrderIsCreated() {
        when(replenishment.evaluate(HOUSEHOLD_ID)).thenReturn(List.of());

        assertTrue(service.checkStock(HOUSEHOLD_ID).isEmpty());

        verifyNoInteractions(orders, executor);
    }

    @Test
    void testCheckStock_PlacesOnlyCreatedOrdersThatAreDue() {
        when(replenishment.evaluate(HOUSEHOLD_ID)).thenReturn(List.of(uuid(1), uuid(2)));
        when(orders.findDueIds(OrderStatus.SCHEDULED, NOW)).thenReturn(List.of(uuid(2), uuid(3)));

        assertEquals(List.of(uuid(1), uuid(2)), service.checkStock(HOUSEHOLD_ID));

        verify(executor, times(1)).place(HOUSEHOLD_ID, uuid(2), Constants.SYSTEM_ACTOR, true);
        verify(executor, never()).place(HOUSEHOLD_ID, uuid(1), Constants.SYSTEM_ACTOR, true);
        verify(executor, never()).place(HOUSEHOLD_ID, uuid(3), Constants.SYSTEM_ACTOR, true);
    }

    @Test
    void testCheckStock_RecordsFailedPlacement() {
        PaymentDeclinedException failure = new PaymentDeclinedException(ExceptionMessages.Payment.cardDeclined());
        when(replenishment.evaluate(HOUSEHOLD_ID)).thenReturn(List.of(uuid(1)));
        when(orders.findDueIds(OrderStatus.SCHEDULED, NOW)).thenReturn(List.of(uuid(1)));
        doThrow(failure).when(executor).place(HOUSEHOLD_ID, uuid(1), Constants.SYSTEM_ACTOR, true);

        service.checkStock(HOUSEHOLD_ID);

        verify(executor, times(1)).recordFailure(HOUSEHOLD_ID, uuid(1), failure);
    }

    @Test
    void testApprove_ThrowsForMember() {
        assertThatThrownBy(() -> service.approve(MEMBER, ORDER_ID))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);

        verify(executor, never()).place(any(UUID.class), any(UUID.class), anyString(), anyBoolean());
    }

    @Test
    void testApprove_PlacesOrderAsOwner() {
        service.approve(OWNER, ORDER_ID);

        verify(executor, times(1)).place(HOUSEHOLD_ID, ORDER_ID, OWNER.name(), false);
    }

    @Test
    void testPlaceScheduled_ThrowsOnUnknownOrder() {
        when(orders.findById(ORDER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.placeScheduled(ORDER_ID))
                .hasMessage(ExceptionMessages.Order.orderNotFound())
                .isExactlyInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void testPlaceScheduled_PlacesAutomatically() {
        when(orders.findById(ORDER_ID)).thenReturn(Optional.of(order(ORDER_ID, shop(), OrderStatus.SCHEDULED)));

        service.placeScheduled(ORDER_ID);

        verify(executor, times(1)).place(HOUSEHOLD_ID, ORDER_ID, Constants.SYSTEM_ACTOR, true);
    }

    @Test
    void testShip_ShipsOrderOfItsHousehold() {
        when(orders.findById(ORDER_ID)).thenReturn(Optional.of(order(ORDER_ID, shop(), OrderStatus.PAID)));

        service.ship(ORDER_ID);

        verify(executor, times(1)).ship(HOUSEHOLD_ID, ORDER_ID);
    }
}
