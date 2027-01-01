package bg.sofia.uni.fmi.smartfridge.dto.output.payment;

import bg.sofia.uni.fmi.smartfridge.model.payment.Payment;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentOperation;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One payment operation.
 */
@Schema(description = "Response body containing information about one payment operation.")
public record PaymentDetailsDTO(
        @Schema(description = "UUID of the payment operation.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "UUID of the order. Null for top-ups.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID orderId,
        @Schema(description = "Kind of the operation.", requiredMode = Schema.RequiredMode.REQUIRED)
        PaymentOperation operation,
        @Schema(description = "Payment method.", requiredMode = Schema.RequiredMode.REQUIRED)
        PaymentType method,
        @Schema(description = "Amount, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal amount,
        @Schema(description = "Indicates whether the operation succeeded.", requiredMode = Schema.RequiredMode.REQUIRED)
        boolean succeeded,
        @Schema(description = "Reason for a declined operation.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String message,
        @Schema(description = "Timestamp of the operation. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date-time")
        Instant at) {

    public static PaymentDetailsDTO from(Payment payment) {
        return new PaymentDetailsDTO(payment.getId(), payment.getOrderId(), payment.getOperation(),
                payment.getMethod(), payment.getAmount(), payment.isSucceeded(), payment.getMessage(),
                payment.getOccurredAt());
    }
}
