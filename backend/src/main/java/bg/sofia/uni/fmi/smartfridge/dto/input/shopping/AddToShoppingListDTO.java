package bg.sofia.uni.fmi.smartfridge.dto.input.shopping;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request body for adding a product to the shopping list.
 */
@Schema(description = "Request body for adding a product to the shopping list.")
public record AddToShoppingListDTO(
        @NotNull(message = ValidationConstants.NULL_PRODUCT)
        @Schema(description = "UUID of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID productId,
        @NotNull(message = ValidationConstants.QUANTITY_RANGE) @DecimalMin(value = "0.001", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE)
        @Schema(description = "Quantity to buy. Must be between 0.001 and 1000, in the unit of the product.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Size(max = 200)
        @Schema(description = "Note for the item. Optional, maximum 200 characters.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 200)
        String note) {
}
