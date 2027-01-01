package bg.sofia.uni.fmi.smartfridge.dto.input.recipe;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One ingredient of a recipe.
 */
@Schema(description = "One ingredient of a recipe.")
public record IngredientDTO(
        @NotNull(message = ValidationConstants.Recipe.NULL_INGREDIENT_PRODUCT)
        @Schema(description = "UUID of the product. Must not repeat within a recipe.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        UUID productId,
        @NotNull(message = ValidationConstants.QUANTITY_RANGE) @DecimalMin(value = "0.001", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE)
        @Schema(description = "Quantity needed. Must be between 0.001 and 1000, in the unit of the product.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity) {
}
