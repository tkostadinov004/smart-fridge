package bg.sofia.uni.fmi.smartfridge.dto.output.shopping;

import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * An item on the shopping list.
 */
@Schema(description = "Response body containing an item on the shopping list.")
public record ShoppingItemDTO(
        @Schema(description = "UUID of the item.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "UUID of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID productId,
        @Schema(description = "Name of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String product,
        @Schema(description = "Unit of the product (l, kg or pcs).", requiredMode = Schema.RequiredMode.REQUIRED)
        String unit,
        @Schema(description = "Quantity to buy.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Schema(description = "Status of the item: PROPOSED (suggested by a member), ACCEPTED or ORDERED.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        ShoppingStatus status,
        @Schema(description = "Name of the user who added the item.", requiredMode = Schema.RequiredMode.REQUIRED)
        String addedBy,
        @Schema(description = "Note for the item.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String note,
        @Schema(description = "UUID of the order that contains the item.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID orderId) {

    public static ShoppingItemDTO from(ShoppingItem item) {
        return new ShoppingItemDTO(item.getId(), item.getProduct().getId(), item.getProduct().getName(),
                item.getProduct().getUnit(), item.getQuantity(), item.getStatus(), item.getAddedBy(), item.getNote(),
                item.getOrderId());
    }
}
