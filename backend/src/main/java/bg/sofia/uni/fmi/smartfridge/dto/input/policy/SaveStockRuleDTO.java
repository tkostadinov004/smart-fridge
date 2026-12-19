package bg.sofia.uni.fmi.smartfridge.dto.input.policy;

import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Request body for the automatic refill rule of a product.
 */
public record SaveStockRuleDTO(
        @NotNull(message = ValidationConstants.StockRule.NULL_MIN_QUANTITY) @DecimalMin(value = "0", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE) BigDecimal minQuantity,
        @NotNull RefillMode refillMode,
        @NotNull(message = ValidationConstants.StockRule.NULL_REFILL_AMOUNT) @DecimalMin(value = "0", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE) BigDecimal refillAmount,
        @DecimalMin(value = "0.01", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE)
        BigDecimal maxUnitPrice,
        @NotNull Set<String> brands) {
}
