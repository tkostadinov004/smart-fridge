package bg.sofia.uni.fmi.smartfridge.dto.input.policy;

import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Request body for the automatic refill rule of a product.
 */
@Schema(description = "Request body for the automatic refill rule of a product.")
public record SaveStockRuleDTO(
        @NotNull(message = ValidationConstants.StockRule.NULL_MIN_QUANTITY) @DecimalMin(value = "0", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE)
        @Schema(description = "Quantity at or below which the product is ordered. Must be between 0 and 1000. A minimum of 0 turns automatic orders off.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal minQuantity,
        @NotNull
        @Schema(description = "Whether to refill up to refillAmount (UP_TO) or to order exactly refillAmount (FIXED).",
                requiredMode = Schema.RequiredMode.REQUIRED)
        RefillMode refillMode,
        @NotNull(message = ValidationConstants.StockRule.NULL_REFILL_AMOUNT) @DecimalMin(value = "0", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE)
        @Schema(description = "Target quantity for UP_TO, quantity to order for FIXED. Must be between 0 and 1000, and above the minimum for UP_TO.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal refillAmount,
        @DecimalMin(value = "0.01", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE)
        @Schema(description = "Highest price per unit for automatic orders, in euro. Optional. Must be between 0.01 and 10000.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        BigDecimal maxUnitPrice,
        @NotNull
        @Schema(description = "Accepted brands. An empty list accepts every brand.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Set<String> brands) {
}
