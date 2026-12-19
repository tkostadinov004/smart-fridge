package bg.sofia.uni.fmi.smartfridge.dto.output.shopping;

import java.util.List;

/**
 * Low products, the shopping list and the merchant comparison.
 */
public record ShoppingListDTO(
        List<LowStockItemDTO> low,
        List<ShoppingItemDTO> items,
        List<MerchantQuoteDTO> quotes) {
}
