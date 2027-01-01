package bg.sofia.uni.fmi.smartfridge.dto.output.recipe;

import bg.sofia.uni.fmi.smartfridge.model.recipe.PlannedUse;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A planned use of a recipe or a product.
 */
@Schema(description = "Response body containing a planned use of a recipe or a product.")
public record PlanDetailsDTO(
        @Schema(description = "UUID of the plan.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "UUID of the recipe. Null when a product is planned.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID recipeId,
        @Schema(description = "UUID of the product. Null when a recipe is planned.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID productId,
        @Schema(description = "Name of the recipe or the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String title,
        @Schema(description = "Quantity of the product. Null when a recipe is planned.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        BigDecimal quantity,
        @Schema(description = "Unit of the product (l, kg or pcs). Null when a recipe is planned.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String unit,
        @Schema(description = "Date of the plan. Format: YYYY-MM-DD.",
                requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date")
        LocalDate plannedFor,
        @Schema(description = "Name of the user who made the plan.", requiredMode = Schema.RequiredMode.REQUIRED)
        String createdBy) {

    public static PlanDetailsDTO from(PlannedUse plan) {
        if (plan.getRecipe() != null) {
            return new PlanDetailsDTO(plan.getId(), plan.getRecipe().getId(), null, plan.getRecipe().getName(), null,
                    null, plan.getPlannedFor(), plan.getCreatedBy());
        }
        return new PlanDetailsDTO(plan.getId(), null, plan.getProduct().getId(), plan.getProduct().getName(),
                plan.getQuantity(), plan.getProduct().getUnit(), plan.getPlannedFor(), plan.getCreatedBy());
    }
}
