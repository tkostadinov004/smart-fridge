package bg.sofia.uni.fmi.smartfridge.dto.input.fridge;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Request body for putting a product in the fridge.
 */
@Schema(description = "Request body for putting a product in the fridge.")
public record AddToFridgeDTO(
        @NotNull(message = ValidationConstants.NULL_PRODUCT)
        @Schema(description = "UUID of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID productId,
        @NotNull(message = ValidationConstants.QUANTITY_RANGE) @DecimalMin(value = "0.001", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE)
        @Schema(description = "Quantity to add. Must be between 0.001 and 1000, in the unit of the product.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Size(max = 80)
        @Schema(description = "Brand of the product. Optional, maximum 80 characters.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 80)
        String brand,
        @Schema(description = "Expiry date. Optional, calculated from the shelf life of the product when missing. Format: YYYY-MM-DD.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date")
        LocalDate expiresOn) {
}
