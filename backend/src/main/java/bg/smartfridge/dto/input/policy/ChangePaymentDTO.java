package bg.smartfridge.dto.input.policy;

import bg.smartfridge.model.payment.PaymentType;
import bg.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for changing the payment method.
 */
public record ChangePaymentDTO(
        @NotNull(message = ValidationConstants.Payment.NULL_METHOD) PaymentType type,
        String cardId,
        @NotBlank(message = ValidationConstants.CONFIRM_PASSWORD) String password) {
}
