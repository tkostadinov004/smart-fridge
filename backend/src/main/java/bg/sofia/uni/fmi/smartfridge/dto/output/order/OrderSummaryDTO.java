package bg.sofia.uni.fmi.smartfridge.dto.output.order;

import bg.sofia.uni.fmi.smartfridge.model.order.OrderOrigin;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Short form of an order, for lists.
 */
@Schema(description = "Response body containing basic information about an order.")
public record OrderSummaryDTO(
        @Schema(description = "UUID of the order.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "Current status of the order.", requiredMode = Schema.RequiredMode.REQUIRED)
        OrderStatus status,
        @Schema(description = "Whether the order was created by the system (AUTO) or by a person (MANUAL).",
                requiredMode = Schema.RequiredMode.REQUIRED)
        OrderOrigin origin,
        @Schema(description = "Name of the user who placed the order. Null for automatic orders.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String createdBy,
        @Schema(description = "Name of the merchant.", requiredMode = Schema.RequiredMode.REQUIRED)
        String merchant,
        @Schema(description = "What caused the order.", requiredMode = Schema.RequiredMode.REQUIRED)
        String triggerNote,
        @Schema(description = "Total with delivery, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal total,
        @Schema(description = "Amount charged at delivery, in euro. Null before the delivery.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        BigDecimal chargedTotal,
        @Schema(description = "Refunded amount, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal refundedTotal,
        @Schema(description = "Payment method of the order. Null before the payment.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        PaymentType paymentType,
        @Schema(description = "Timestamp when the order was created. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date-time")
        Instant createdAt,
        @Schema(description = "Timestamp when a scheduled order proceeds on its own. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date-time")
        Instant reviewUntil,
        @Schema(description = "Timestamp when the order was delivered. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date-time")
        Instant deliveredAt) {

    public static OrderSummaryDTO from(PurchaseOrder order) {
        return new OrderSummaryDTO(order.getId(), order.getStatus(), order.getOrigin(), order.getCreatedBy(),
                order.getMerchant().getName(), order.getTriggerNote(), order.getTotal(), order.getChargedTotal(), order.getRefundedTotal(),
                order.getPaymentType(), order.getCreatedAt(), order.getReviewUntil(), order.getDeliveredAt());
    }
}
