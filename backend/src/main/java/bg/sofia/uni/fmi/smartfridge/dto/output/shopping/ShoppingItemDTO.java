package bg.sofia.uni.fmi.smartfridge.dto.output.shopping;

import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;

import java.math.BigDecimal;

/**
 * An item on the shopping list.
 */
public record ShoppingItemDTO(
        Long id,
        Long productId,
        String product,
        String unit,
        BigDecimal quantity,
        ShoppingStatus status,
        String addedBy,
        String note,
        Long orderId) {

    public static ShoppingItemDTO from(ShoppingItem item) {
        return new ShoppingItemDTO(item.getId(), item.getProduct().getId(), item.getProduct().getName(),
                item.getProduct().getUnit(), item.getQuantity(), item.getStatus(), item.getAddedBy(), item.getNote(),
                item.getOrderId());
    }
}
