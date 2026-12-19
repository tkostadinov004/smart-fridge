package bg.sofia.uni.fmi.smartfridge.dto.output.fridge;

import java.util.List;

/**
 * Result of a change to the fridge: the orders it triggered.
 */
public record FridgeChangeDTO(
        List<Long> newOrderIds) {
}
