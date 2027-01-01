package bg.sofia.uni.fmi.smartfridge.dto.input.shopping;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request body for ordering the shopping list now, optionally within a budget and from one merchant.
 */
@Schema(description = "Request body for ordering the shopping list now, optionally within a budget and from one merchant.")
public record OrderNowDTO(
        @DecimalMin(value = "1", message = ValidationConstants.Shopping.MIN_ORDER_TOTAL)
        @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE)
        @Schema(description = "The most the order may cost with delivery, in euro. Optional. Must be between 1 and 10000.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        BigDecimal maxTotal,
        @Schema(description = "UUID of the merchant to order from. Optional, the best merchant is chosen when missing.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID merchantId) {
}
