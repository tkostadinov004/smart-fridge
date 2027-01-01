package bg.sofia.uni.fmi.smartfridge.dto.output.order;

import bg.sofia.uni.fmi.smartfridge.dto.output.payment.PaymentDetailsDTO;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Full details of an order, with its rule checks and payments.
 */
@Schema(description = "Response body containing detailed information about an order, with its rule checks and payments.")
public record OrderDetailsDTO(
        @Schema(description = "Basic information about the order.", requiredMode = Schema.RequiredMode.REQUIRED)
        OrderSummaryDTO summary,
        @Schema(description = "Why the order proceeds on its own or waits for approval.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String decisionNote,
        @Schema(description = "Why the last attempt to place the order failed.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String failureNote,
        @Schema(description = "Number of failed payment attempts.", requiredMode = Schema.RequiredMode.REQUIRED)
        int paymentAttempts,
        @Schema(description = "Name of the user who approved the order. Null for automatic payments.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String approvedBy,
        @Schema(description = "Receipt number, once the order is delivered.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String receiptNumber,
        @Schema(description = "Price of the products, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal subtotal,
        @Schema(description = "Delivery fee, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal deliveryFee,
        @Schema(description = "Delivery time of the merchant, in hours.", requiredMode = Schema.RequiredMode.REQUIRED)
        int deliveryHours,
        @Schema(description = "Timestamp when the order was placed. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date-time")
        Instant placedAt,
        @Schema(description = "Timestamp when the merchant sent the order. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date-time")
        Instant shippedAt,
        @Schema(description = "Timestamp when the order was cancelled. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date-time")
        Instant closedAt,
        @Schema(description = "Ordered products.", requiredMode = Schema.RequiredMode.REQUIRED)
        List<OrderLineDTO> lines,
        @Schema(description = "Results of the rule checks, failed ones first.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<OrderCheckDTO> checks,
        @Schema(description = "Payment operations of the order.", requiredMode = Schema.RequiredMode.REQUIRED)
        List<PaymentDetailsDTO> payments) {
}
