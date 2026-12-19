package bg.smartfridge.dto.output.recipe;

import java.math.BigDecimal;

/**
 * A recipe ingredient and how much of it is in the fridge.
 */
public record IngredientDetailsDTO(
        Long productId,
        String product,
        String unit,
        BigDecimal quantity,
        BigDecimal available) {
}
