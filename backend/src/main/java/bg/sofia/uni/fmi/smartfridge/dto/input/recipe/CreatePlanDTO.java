package bg.sofia.uni.fmi.smartfridge.dto.input.recipe;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request body for planning a recipe, or a quantity of a product, for a date.
 */
public record CreatePlanDTO(
        Long recipeId,
        Long productId,
        @DecimalMin(value = "0.001", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE) BigDecimal quantity,
        @NotNull(message = ValidationConstants.Recipe.NULL_PLAN_DATE) LocalDate plannedFor) {
}
