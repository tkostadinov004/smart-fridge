package bg.sofia.uni.fmi.smartfridge.dto.output.order;

import bg.sofia.uni.fmi.smartfridge.dto.output.payment.PaymentDetailsDTO;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Full details of an order, with its rule checks and payments.
 */
public record OrderDetailsDTO(
        OrderSummaryDTO summary,
        String decisionNote,
        String failureNote,
        int paymentAttempts,
        String approvedBy,
        String receiptNumber,
        BigDecimal subtotal,
        BigDecimal deliveryFee,
        int deliveryHours,
        Instant placedAt,
        Instant shippedAt,
        Instant closedAt,
        List<OrderLineDTO> lines,
        List<OrderCheckDTO> checks,
        List<PaymentDetailsDTO> payments) {
}
