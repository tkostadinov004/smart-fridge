package bg.sofia.uni.fmi.smartfridge.dto.input.recipe;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Request body for planning a recipe, or a quantity of a product, for a date.
 */
@Schema(description = "Request body for planning a recipe, or a quantity of a product, for a date.")
public record CreatePlanDTO(
        @Schema(description = "UUID of the recipe. Required unless a product and a quantity are given.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID recipeId,
        @Schema(description = "UUID of the product. Required without a recipe, ignored otherwise.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID productId,
        @DecimalMin(value = "0.001", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE)
        @Schema(description = "Quantity of the product. Required without a recipe, ignored otherwise. Must be between 0.001 and 1000, in the unit of the product.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        BigDecimal quantity,
        @NotNull(message = ValidationConstants.Recipe.NULL_PLAN_DATE)
        @Schema(description = "Date of the plan. Must not be in the past. Format: YYYY-MM-DD.",
                requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date")
        LocalDate plannedFor) {
}
