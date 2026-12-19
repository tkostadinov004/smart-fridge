package bg.sofia.uni.fmi.smartfridge.dto.input.fridge;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request body for correcting the quantity or expiry date of a batch.
 */
public record CorrectBatchDTO(
        @NotNull(message = ValidationConstants.QUANTITY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE) BigDecimal quantity,
        LocalDate expiresOn) {
}
