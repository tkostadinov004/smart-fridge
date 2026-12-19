package bg.smartfridge.dto.output.payment;

import bg.smartfridge.model.payment.Payment;
import bg.smartfridge.model.payment.PaymentOperation;
import bg.smartfridge.model.payment.PaymentType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One payment operation.
 */
public record PaymentDetailsDTO(
        Long id,
        Long orderId,
        PaymentOperation operation,
        PaymentType method,
        BigDecimal amount,
        boolean succeeded,
        String message,
        Instant at) {

    public static PaymentDetailsDTO from(Payment payment) {
        return new PaymentDetailsDTO(payment.getId(), payment.getOrderId(), payment.getOperation(),
                payment.getMethod(), payment.getAmount(), payment.isSucceeded(), payment.getMessage(),
                payment.getOccurredAt());
    }
}
