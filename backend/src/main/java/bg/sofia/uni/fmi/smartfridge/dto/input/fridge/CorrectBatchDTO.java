package bg.sofia.uni.fmi.smartfridge.dto.input.fridge;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request body for correcting the quantity or expiry date of a batch.
 */
@Schema(description = "Request body for correcting the quantity or expiry date of a batch.")
public record CorrectBatchDTO(
        @NotNull(message = ValidationConstants.QUANTITY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.QUANTITY_RANGE)
        @DecimalMax(value = "1000", message = ValidationConstants.QUANTITY_RANGE)
        @Schema(description = "Actual quantity of the batch. Must be between 0 and 1000. A quantity of 0 removes the batch.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Schema(description = "Expiry date of the batch. A missing date clears the current one. Format: YYYY-MM-DD.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date")
        LocalDate expiresOn) {
}
