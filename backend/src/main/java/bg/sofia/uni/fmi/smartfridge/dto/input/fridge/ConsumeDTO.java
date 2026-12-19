package bg.sofia.uni.fmi.smartfridge.dto.input.fridge;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Request body for taking a product out of the fridge.
 */
public record ConsumeDTO(
        @NotNull Long productId,
        @NotNull(message = ValidationConstants.QUANTITY_RANGE) @DecimalMin(value = "0.001", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE) BigDecimal quantity,
        boolean thrownAway,
        @Size(max = 200) String note) {
}
