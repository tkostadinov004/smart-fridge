package bg.sofia.uni.fmi.smartfridge.dto.output.fridge;

import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeEvent;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * An entry of the fridge history.
 */
@Schema(description = "Response body containing an entry of the fridge history.")
public record FridgeEventDTO(
        @Schema(description = "UUID of the entry.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "Name of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String product,
        @Schema(description = "Unit of the product (l, kg or pcs).", requiredMode = Schema.RequiredMode.REQUIRED)
        String unit,
        @Schema(description = "What happened to the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        EventType type,
        @Schema(description = "Quantity of the change. For CORRECTED, the quantity after the correction.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Schema(description = "Name of the user who made the change, or of the system.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String actor,
        @Schema(description = "Note for the change.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String note,
        @Schema(description = "Timestamp of the change. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date-time")
        Instant at) {

    public static FridgeEventDTO from(FridgeEvent event) {
        return new FridgeEventDTO(event.getId(), event.getProduct().getName(), event.getProduct().getUnit(),
                event.getType(), event.getQuantity(), event.getActor(), event.getNote(), event.getOccurredAt());
    }
}
