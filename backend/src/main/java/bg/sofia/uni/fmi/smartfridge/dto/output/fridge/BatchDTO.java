package bg.sofia.uni.fmi.smartfridge.dto.output.fridge;

import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One batch of a product in the fridge.
 */
@Schema(description = "Response body containing information about one batch of a product in the fridge.")
public record BatchDTO(
        @Schema(description = "UUID of the batch.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "Brand of the batch.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String brand,
        @Schema(description = "Remaining quantity, in the unit of the product.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Schema(description = "Timestamp when the batch was added. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date-time")
        Instant addedAt,
        @Schema(description = "Expiry date of the batch. Format: YYYY-MM-DD.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date")
        LocalDate expiresOn) {

    public static BatchDTO from(FridgeItem item) {
        return new BatchDTO(item.getId(), item.getBrand(), item.getQuantity(), item.getAddedAt(), item.getExpiresOn());
    }
}
