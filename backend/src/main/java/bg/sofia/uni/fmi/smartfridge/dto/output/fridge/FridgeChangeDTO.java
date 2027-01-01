package bg.sofia.uni.fmi.smartfridge.dto.output.fridge;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

/**
 * Result of a change to the fridge: the orders it triggered.
 */
@Schema(description = "Response body containing the orders that a change triggered.")
public record FridgeChangeDTO(
        @Schema(description = "UUIDs of the created orders. Empty when nothing was ordered.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<UUID> newOrderIds) {
}
