package bg.sofia.uni.fmi.smartfridge.dto.input.recipe;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * One ingredient of a recipe.
 */
public record IngredientDTO(
        @NotNull(message = ValidationConstants.Recipe.NULL_INGREDIENT_PRODUCT) Long productId,
        @NotNull(message = ValidationConstants.QUANTITY_RANGE) @DecimalMin(value = "0.001", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE) BigDecimal quantity) {
}
