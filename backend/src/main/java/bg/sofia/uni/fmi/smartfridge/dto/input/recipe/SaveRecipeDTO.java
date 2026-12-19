package bg.sofia.uni.fmi.smartfridge.dto.input.recipe;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request body for creating or updating a recipe.
 */
public record SaveRecipeDTO(
        @NotBlank(message = ValidationConstants.Recipe.BLANK_NAME) @Size(max = 120) String name,
        @Size(max = 4000) String instructions,
        @NotNull @Valid @Size(min = 1, message = ValidationConstants.Recipe.NO_INGREDIENTS) List<IngredientDTO> ingredients) {
}
