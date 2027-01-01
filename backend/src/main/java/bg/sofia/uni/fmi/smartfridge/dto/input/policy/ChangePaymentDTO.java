package bg.sofia.uni.fmi.smartfridge.dto.input.policy;

import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for changing the payment method.
 */
@Schema(description = "Request body for changing the payment method.")
public record ChangePaymentDTO(
        @NotNull(message = ValidationConstants.Payment.NULL_METHOD)
        @Schema(description = "New payment method.", requiredMode = Schema.RequiredMode.REQUIRED)
        PaymentType type,
        @Schema(description = "Test card to pay with (ok, limited or declined). Required when the payment method is CARD.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, example = "ok")
        String cardId,
        @NotBlank(message = ValidationConstants.CONFIRM_PASSWORD)
        @Schema(description = "Password of the logged-in user, as confirmation. Must not be blank.",
                requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1)
        String password) {
}
