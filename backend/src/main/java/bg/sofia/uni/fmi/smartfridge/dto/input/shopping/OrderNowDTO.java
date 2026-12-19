package bg.sofia.uni.fmi.smartfridge.dto.input.shopping;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

/**
 * Request body for ordering the shopping list now, optionally within a budget.
 */
public record OrderNowDTO(
        @DecimalMin(value = "1", message = ValidationConstants.Shopping.MIN_ORDER_TOTAL)
        @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE) BigDecimal maxTotal) {
}
