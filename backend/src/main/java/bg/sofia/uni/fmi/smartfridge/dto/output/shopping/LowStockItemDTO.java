package bg.sofia.uni.fmi.smartfridge.dto.output.shopping;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A product that is at or below its minimum.
 */
@Schema(description = "Response body containing a product that is at or below its minimum.")
public record LowStockItemDTO(
        @Schema(description = "UUID of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID productId,
        @Schema(description = "Name of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String product,
        @Schema(description = "Unit of the product (l, kg or pcs).", requiredMode = Schema.RequiredMode.REQUIRED)
        String unit,
        @Schema(description = "Quantity to order.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Schema(description = "Quantity in open orders.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal onOrder,
        @Schema(description = "Timestamp until which automatic orders of the product are paused. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date-time")
        Instant snoozedUntil) {
}
