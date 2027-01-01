package bg.sofia.uni.fmi.smartfridge.dto.output.fridge;

import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

/**
 * The automatic refill rule of a product.
 */
@Schema(description = "Response body containing the automatic refill rule of a product.")
public record StockRuleDetailsDTO(
        @Schema(description = "Quantity at or below which the product is ordered. 0 means it is not ordered automatically.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal minQuantity,
        @Schema(description = "Whether to refill up to refillAmount (UP_TO) or to order exactly refillAmount (FIXED).",
                requiredMode = Schema.RequiredMode.REQUIRED)
        RefillMode refillMode,
        @Schema(description = "Target quantity for UP_TO, quantity to order for FIXED.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal refillAmount,
        @Schema(description = "Highest price per unit for automatic orders, in euro.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        BigDecimal maxUnitPrice,
        @Schema(description = "Accepted brands. Empty when every brand is accepted.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Set<String> brands,
        @Schema(description = "Timestamp until which automatic orders of the product are paused. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date-time")
        Instant snoozedUntil) {

    public static StockRuleDetailsDTO from(StockRule rule) {
        return rule == null ? null : new StockRuleDetailsDTO(rule.getMinQuantity(), rule.getRefillMode(),
                rule.getRefillAmount(), rule.getMaxUnitPrice(), Set.copyOf(rule.getBrands()), rule.getSnoozedUntil());
    }
}
