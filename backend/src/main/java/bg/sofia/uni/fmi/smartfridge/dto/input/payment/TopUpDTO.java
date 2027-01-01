package bg.sofia.uni.fmi.smartfridge.dto.input.payment;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Request body for topping up the wallet.
 */
@Schema(description = "Request body for topping up the wallet.")
public record TopUpDTO(
        @NotNull(message = ValidationConstants.Payment.NULL_AMOUNT)
        @DecimalMin(value = "1", message = ValidationConstants.Payment.MIN_TOP_UP)
        @DecimalMax(value = "1000", message = ValidationConstants.Payment.MAX_TOP_UP)
        @Digits(integer = 4, fraction = 2, message = ValidationConstants.Payment.TOP_UP_DIGITS)
        @Schema(description = "Amount in euro. Must be between 1 and 1000, with at most 2 decimal places.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal amount,
        @NotBlank @Size(max = 60)
        @Schema(description = "Unique key of the request, chosen by the client. Repeating a request with the same key has no further effect. Must not be blank and must be at most 60 characters.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 60, minLength = 1)
        String requestId) {
}
