package bg.sofia.uni.fmi.smartfridge.dto.output.order;

import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One line of an order.
 */
@Schema(description = "Response body containing information about one line of an order.")
public record OrderLineDTO(
        @Schema(description = "UUID of the order line.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "UUID of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID productId,
        @Schema(description = "Name of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String product,
        @Schema(description = "Unit of the product (l, kg or pcs).", requiredMode = Schema.RequiredMode.REQUIRED)
        String unit,
        @Schema(description = "Brand of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String brand,
        @Schema(description = "Quantity in one pack, in the unit of the product.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal packSize,
        @Schema(description = "Price of one pack, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal packPrice,
        @Schema(description = "Number of ordered packs.", requiredMode = Schema.RequiredMode.REQUIRED)
        int packs,
        @Schema(description = "Number of delivered packs. Null before the delivery.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        Integer deliveredPacks,
        @Schema(description = "Number of returned packs.", requiredMode = Schema.RequiredMode.REQUIRED)
        int refundedPacks,
        @Schema(description = "Why the product was ordered.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String reason) {

    public static OrderLineDTO from(OrderLine line) {
        return new OrderLineDTO(line.getId(), line.getProduct().getId(), line.getProduct().getName(),
                line.getProduct().getUnit(), line.getBrand(), line.getPackSize(), line.getPackPrice(), line.getPacks(),
                line.getDeliveredPacks(), line.getRefundedPacks(), line.getReason());
    }
}
