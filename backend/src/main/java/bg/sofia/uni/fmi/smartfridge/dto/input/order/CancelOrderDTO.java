package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Request body for cancelling an order.
 */
public record CancelOrderDTO(
        @Min(0) @Max(365) int snoozeDays) {
}
