package bg.sofia.uni.fmi.smartfridge.dto.output.order;

import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;

import java.math.BigDecimal;

/**
 * One line of an order.
 */
public record OrderLineDTO(
        Long id,
        Long productId,
        String product,
        String unit,
        String brand,
        BigDecimal packSize,
        BigDecimal packPrice,
        int packs,
        Integer deliveredPacks,
        int refundedPacks,
        String reason) {

    public static OrderLineDTO from(OrderLine line) {
        return new OrderLineDTO(line.getId(), line.getProduct().getId(), line.getProduct().getName(),
                line.getProduct().getUnit(), line.getBrand(), line.getPackSize(), line.getPackPrice(), line.getPacks(),
                line.getDeliveredPacks(), line.getRefundedPacks(), line.getReason());
    }
}
