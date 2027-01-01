package bg.sofia.uni.fmi.smartfridge.dto.output.shopping;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Low products, the shopping list and the merchant comparison.
 */
@Schema(description = "Response body containing the low products, the shopping list and the merchant comparison.")
public record ShoppingListDTO(
        @Schema(description = "Products at or below their minimum.", requiredMode = Schema.RequiredMode.REQUIRED)
        List<LowStockItemDTO> low,
        @Schema(description = "Items on the shopping list.", requiredMode = Schema.RequiredMode.REQUIRED)
        List<ShoppingItemDTO> items,
        @Schema(description = "Quotes of the allowed merchants, best first. Empty when there is nothing to order.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<MerchantQuoteDTO> quotes,
        @Schema(description = "Why the first merchant is the best one. Null when no merchant can take the order.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String recommendation) {
}
