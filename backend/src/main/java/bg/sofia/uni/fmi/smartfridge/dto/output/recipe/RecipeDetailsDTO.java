package bg.sofia.uni.fmi.smartfridge.dto.output.recipe;

import java.util.List;

/**
 * A recipe and whether everything for it is in the fridge.
 */
public record RecipeDetailsDTO(
        Long id,
        String name,
        String instructions,
        List<IngredientDetailsDTO> ingredients,
        boolean ready) {
}
