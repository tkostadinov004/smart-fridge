package bg.sofia.uni.fmi.smartfridge.dto.input.fridge;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request body for taking a product out of the fridge.
 */
@Schema(description = "Request body for taking a product out of the fridge.")
public record ConsumeDTO(
        @NotNull
        @Schema(description = "UUID of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID productId,
        @NotNull(message = ValidationConstants.QUANTITY_RANGE) @DecimalMin(value = "0.001", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE)
        @Schema(description = "Quantity to take out. Must be between 0.001 and 1000, in the unit of the product.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Schema(description = "Whether the product was thrown away instead of used. Defaults to false.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        boolean thrownAway,
        @Size(max = 200)
        @Schema(description = "Note for the fridge history. Optional, maximum 200 characters.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 200)
        String note) {
}
