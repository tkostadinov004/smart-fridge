package bg.sofia.uni.fmi.smartfridge.dto.output.fridge;

import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeEvent;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * An entry of the fridge history.
 */
public record FridgeEventDTO(
        Long id,
        String product,
        String unit,
        EventType type,
        BigDecimal quantity,
        String actor,
        String note,
        Instant at) {

    public static FridgeEventDTO from(FridgeEvent event) {
        return new FridgeEventDTO(event.getId(), event.getProduct().getName(), event.getProduct().getUnit(),
                event.getType(), event.getQuantity(), event.getActor(), event.getNote(), event.getOccurredAt());
    }
}
