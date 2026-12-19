package bg.sofia.uni.fmi.smartfridge.dto.output.shopping;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A product that is at or below its minimum.
 */
public record LowStockItemDTO(
        Long productId,
        String product,
        String unit,
        BigDecimal quantity,
        BigDecimal onOrder,
        Instant snoozedUntil) {
}
