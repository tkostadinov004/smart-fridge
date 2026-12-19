package bg.sofia.uni.fmi.smartfridge.dto.output.recipe;

import bg.sofia.uni.fmi.smartfridge.model.recipe.PlannedUse;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A planned use of a recipe or a product.
 */
public record PlanDetailsDTO(
        Long id,
        Long recipeId,
        Long productId,
        String title,
        BigDecimal quantity,
        String unit,
        LocalDate plannedFor,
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
