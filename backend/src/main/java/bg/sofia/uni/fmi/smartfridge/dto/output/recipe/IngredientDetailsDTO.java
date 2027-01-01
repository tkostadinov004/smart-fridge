package bg.sofia.uni.fmi.smartfridge.dto.output.recipe;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A recipe ingredient and how much of it is in the fridge.
 */
@Schema(description = "Response body containing a recipe ingredient and how much of it is in the fridge.")
public record IngredientDetailsDTO(
        @Schema(description = "UUID of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID productId,
        @Schema(description = "Name of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String product,
        @Schema(description = "Unit of the product (l, kg or pcs).", requiredMode = Schema.RequiredMode.REQUIRED)
        String unit,
        @Schema(description = "Quantity needed.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Schema(description = "Quantity in the fridge.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal available) {
}
