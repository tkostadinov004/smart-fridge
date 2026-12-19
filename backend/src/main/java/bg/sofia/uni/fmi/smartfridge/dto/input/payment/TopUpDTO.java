package bg.sofia.uni.fmi.smartfridge.dto.input.payment;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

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
public record TopUpDTO(
        @NotNull(message = ValidationConstants.Payment.NULL_AMOUNT)
        @DecimalMin(value = "1", message = ValidationConstants.Payment.MIN_TOP_UP)
        @DecimalMax(value = "1000", message = ValidationConstants.Payment.MAX_TOP_UP)
        @Digits(integer = 4, fraction = 2, message = ValidationConstants.Payment.TOP_UP_DIGITS) BigDecimal amount,
        @NotBlank @Size(max = 60) String requestId) {
}
