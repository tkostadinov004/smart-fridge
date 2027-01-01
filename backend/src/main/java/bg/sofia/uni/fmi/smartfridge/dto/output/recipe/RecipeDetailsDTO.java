package bg.sofia.uni.fmi.smartfridge.dto.output.recipe;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

/**
 * A recipe and whether everything for it is in the fridge.
 */
@Schema(description = "Response body containing detailed information about a recipe.")
public record RecipeDetailsDTO(
        @Schema(description = "UUID of the recipe.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "Name of the recipe.", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
        @Schema(description = "Cooking instructions.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String instructions,
        @Schema(description = "Ingredients of the recipe.", requiredMode = Schema.RequiredMode.REQUIRED)
        List<IngredientDetailsDTO> ingredients,
        @Schema(description = "Indicates whether everything for the recipe is in the fridge.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        boolean ready) {
}
