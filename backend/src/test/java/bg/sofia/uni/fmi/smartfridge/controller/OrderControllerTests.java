package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.order.CancelOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.DeliverOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.EditOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.LinePacksDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.RefundOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderSummaryDTO;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.order.InvalidOrderStateException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OutOfStockException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.order;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {OrderController.class})
public class OrderControllerTests extends BaseControllerTests {
    private static final UUID LINE_ID = uuid(1);
    private static final String ORDER_URL = "/api/orders/%s".formatted(ORDER_ID);
    private static final List<LinePacksDTO> LINES = List.of(new LinePacksDTO(LINE_ID, 2));
    private static final RefundOrderDTO REFUND_DTO = new RefundOrderDTO(LINES, "Broken", "refund-1");

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private OrderFlowService orderFlowService;

    @MockitoBean
    private OrderExecutionService orderExecutionService;

    private static OrderSummaryDTO summary(OrderStatus status) {
        return OrderSummaryDTO.from(order(ORDER_ID, shop(), status));
    }

    private static OrderDetailsDTO details(OrderStatus status) {
        return new OrderDetailsDTO(summary(status), "Decided.", null, 0, null, null, BigDecimal.ZERO,
                BigDecimal.ZERO, 24, null, null, null, List.of(), List.of(), List.of());
    }

    @Test
    public void testGetOrder_ReturnsBadRequestOnOldNumericId() throws Exception {
        mockMvc.perform(asOwner(get("/api/orders/12")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.unreadableRequest()));
    }

    @Test
    public void testGetAllOrders_ReturnsOk() throws Exception {
        when(orderService.list(HOUSEHOLD_ID)).thenReturn(List.of(summary(OrderStatus.SCHEDULED)));

        mockMvc.perform(asMember(get("/api/orders")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ORDER_ID.toString()))
                .andExpect(jsonPath("$[0].status").value(OrderStatus.SCHEDULED.name()))
                .andExpect(jsonPath("$[0].merchant").value("Shop"));
    }

    @Test
    public void testGetAllOrders_ReturnsUnauthorizedWithoutToken() throws Exception {
        unauthorizedRequest(get("/api/orders"));
    }

    @Test
    public void testGetOrder_ReturnsOk() throws Exception {
        when(orderService.get(HOUSEHOLD_ID, ORDER_ID)).thenReturn(details(OrderStatus.AWAITING_APPROVAL));

        mockMvc.perform(asOwner(get(ORDER_URL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.id").value(ORDER_ID.toString()))
                .andExpect(jsonPath("$.decisionNote").value("Decided."));
    }

    @Test
    public void testGetOrder_ReturnsNotFoundWhenMissing() throws Exception {
        when(orderService.get(HOUSEHOLD_ID, ORDER_ID))
                .thenThrow(new OrderNotFoundException(ExceptionMessages.Order.orderNotFound()));

        mockMvc.perform(asOwner(get(ORDER_URL)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Order.orderNotFound()));
    }

    @Test
    public void testEditOrder_ReturnsUpdatedOrder() throws Exception {
        when(orderService.get(HOUSEHOLD_ID, ORDER_ID)).thenReturn(details(OrderStatus.AWAITING_APPROVAL));

        mockMvc.perform(asOwner(put(ORDER_URL))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new EditOrderDTO(LINES))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.id").value(ORDER_ID.toString()));

        verify(orderService).edit(OWNER, ORDER_ID, Map.of(LINE_ID, 2));
    }

    @Test
    public void testEditOrder_KeepsLastValueForRepeatedLine() throws Exception {
        EditOrderDTO dto = new EditOrderDTO(List.of(new LinePacksDTO(LINE_ID, 2), new LinePacksDTO(LINE_ID, 5)));

        mockMvc.perform(asOwner(put(ORDER_URL))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(dto)))
                .andExpect(status().isOk());

        verify(orderService).edit(OWNER, ORDER_ID, Map.of(LINE_ID, 5));
    }

    @Test
    public void testEditOrder_ReturnsBadRequestOnInvalidData() throws Exception {
        EditOrderDTO invalid = new EditOrderDTO(List.of(new LinePacksDTO(null, -1)));

        mockMvc.perform(asOwner(put(ORDER_URL))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['lines[0].lineId']").exists())
                .andExpect(jsonPath("$.fields['lines[0].packs']").exists());
        verify(orderService, never()).edit(any(), any(), any());
    }

    @Test
    public void testEditOrder_ReturnsBadRequestWhenLinesAreMissing() throws Exception {
        mockMvc.perform(asOwner(put(ORDER_URL))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new EditOrderDTO(null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.lines").exists());
    }

    @Test
    public void testApproveOrder_ReturnsApprovedOrder() throws Exception {
        when(orderService.get(HOUSEHOLD_ID, ORDER_ID)).thenReturn(details(OrderStatus.PAID));

        mockMvc.perform(asOwner(post(ORDER_URL + "/approve")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value(OrderStatus.PAID.name()));

        verify(orderFlowService).approve(OWNER, ORDER_ID);
    }

    @Test
    public void testApproveOrder_ReturnsForbiddenWhenNotOwner() throws Exception {
        doThrow(new NotHouseholdOwnerException(ExceptionMessages.Auth.ownerOnly()))
                .when(orderFlowService).approve(MEMBER, ORDER_ID);

        mockMvc.perform(asMember(post(ORDER_URL + "/approve")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Auth.ownerOnly()));
    }

    @Test
    public void testApproveOrder_ReturnsPaymentRequiredWhenPaymentIsDeclined() throws Exception {
        doThrow(new PaymentDeclinedException(ExceptionMessages.Payment.cardDeclined()))
                .when(orderFlowService).approve(OWNER, ORDER_ID);

        mockMvc.perform(asOwner(post(ORDER_URL + "/approve")))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Payment.cardDeclined()));
    }

    @Test
    public void testApproveOrder_ReturnsConflictWhenOutOfStock() throws Exception {
        String message = ExceptionMessages.Order.outOfStock("Shop", "Milk", "Meadow");
        doThrow(new OutOfStockException(message)).when(orderFlowService).approve(OWNER, ORDER_ID);

        mockMvc.perform(asOwner(post(ORDER_URL + "/approve")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(message));
    }

    @Test
    public void testCancelOrder_ReturnsCancelledOrder() throws Exception {
        when(orderService.get(HOUSEHOLD_ID, ORDER_ID)).thenReturn(details(OrderStatus.CANCELLED));

        mockMvc.perform(asOwner(post(ORDER_URL + "/cancel"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new CancelOrderDTO(7))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value(OrderStatus.CANCELLED.name()));

        verify(orderExecutionService).cancel(OWNER, ORDER_ID, 7);
    }

    @Test
    public void testCancelOrder_ReturnsBadRequestOnInvalidSnooze() throws Exception {
        mockMvc.perform(asOwner(post(ORDER_URL + "/cancel"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new CancelOrderDTO(366))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.snoozeDays").exists());
        verify(orderExecutionService, never()).cancel(any(), any(), anyInt());
    }

    @Test
    public void testCancelOrder_ReturnsConflictWhenAlreadySent() throws Exception {
        doThrow(new InvalidOrderStateException(ExceptionMessages.Order.alreadySent()))
                .when(orderExecutionService).cancel(OWNER, ORDER_ID, 0);

        mockMvc.perform(asOwner(post(ORDER_URL + "/cancel"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new CancelOrderDTO(0))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Order.alreadySent()));
    }

    @Test
    public void testDeliverOrder_ReturnsDeliveredOrder() throws Exception {
        when(orderService.get(HOUSEHOLD_ID, ORDER_ID)).thenReturn(details(OrderStatus.DELIVERED));

        mockMvc.perform(asMember(post(ORDER_URL + "/deliver"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new DeliverOrderDTO(LINES))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value(OrderStatus.DELIVERED.name()));

        verify(orderExecutionService).deliver(MEMBER, ORDER_ID, Map.of(LINE_ID, 2));
    }

    @Test
    public void testDeliverOrder_ReturnsConflictWhenNotPaid() throws Exception {
        doThrow(new InvalidOrderStateException(ExceptionMessages.Order.notPaid()))
                .when(orderExecutionService).deliver(eq(OWNER), eq(ORDER_ID), any());

        mockMvc.perform(asOwner(post(ORDER_URL + "/deliver"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new DeliverOrderDTO(LINES))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Order.notPaid()));
    }

    @Test
    public void testRefundOrder_ReturnsRefundedOrder() throws Exception {
        when(orderService.get(HOUSEHOLD_ID, ORDER_ID)).thenReturn(details(OrderStatus.DELIVERED));

        mockMvc.perform(asOwner(post(ORDER_URL + "/refund"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(REFUND_DTO)))
                .andExpect(status().isOk());

        verify(orderExecutionService).refund(OWNER, ORDER_ID, Map.of(LINE_ID, 2), "Broken", "refund-1");
    }

    @Test
    public void testRefundOrder_ReturnsBadRequestOnInvalidData() throws Exception {
        RefundOrderDTO invalid = new RefundOrderDTO(LINES, "", "");

        mockMvc.perform(asOwner(post(ORDER_URL + "/refund"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.reason").value(ValidationConstants.Order.BLANK_REFUND_REASON))
                .andExpect(jsonPath("$.fields.requestId").exists());
    }

    @Test
    public void testRefundOrder_ReturnsConflictWhenNothingToRefund() throws Exception {
        doThrow(new InvalidOrderStateException(ExceptionMessages.Order.nothingToRefund()))
                .when(orderExecutionService).refund(any(), any(), any(), any(), any());

        mockMvc.perform(asOwner(post(ORDER_URL + "/refund"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(REFUND_DTO)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Order.nothingToRefund()));
    }
}
