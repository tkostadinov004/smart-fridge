package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Request body for cancelling an order.
 */
@Schema(description = "Request body for cancelling an order.")
public record CancelOrderDTO(
        @Min(0) @Max(365)
        @Schema(description = "Number of days in which the products are not ordered automatically. Must be between 0 and 365. Defaults to 0.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        int snoozeDays) {
}
