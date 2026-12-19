package bg.sofia.uni.fmi.smartfridge.dto.output.fridge;

import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * One batch of a product in the fridge.
 */
public record BatchDTO(
        Long id,
        String brand,
        BigDecimal quantity,
        Instant addedAt,
        LocalDate expiresOn) {

    public static BatchDTO from(FridgeItem item) {
        return new BatchDTO(item.getId(), item.getBrand(), item.getQuantity(), item.getAddedAt(), item.getExpiresOn());
    }
}
