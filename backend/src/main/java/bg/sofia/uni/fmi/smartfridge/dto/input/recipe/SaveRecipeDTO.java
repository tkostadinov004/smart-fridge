package bg.sofia.uni.fmi.smartfridge.dto.input.recipe;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request body for creating or updating a recipe.
 */
@Schema(description = "Request body for creating or updating a recipe.")
public record SaveRecipeDTO(
        @NotBlank(message = ValidationConstants.Recipe.BLANK_NAME) @Size(max = 120)
        @Schema(description = "Name of the recipe. Must not be blank and must be at most 120 characters.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 120, minLength = 1)
        String name,
        @Size(max = 4000)
        @Schema(description = "Cooking instructions. Optional, maximum 4000 characters.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 4000)
        String instructions,
        @NotNull @Valid @Size(min = 1, message = ValidationConstants.Recipe.NO_INGREDIENTS)
        @Schema(description = "Ingredients of the recipe. At least one is required.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<IngredientDTO> ingredients) {
}
