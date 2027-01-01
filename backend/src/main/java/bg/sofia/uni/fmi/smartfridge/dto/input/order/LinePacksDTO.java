package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Number of packs for one order line.
 */
@Schema(description = "Number of packs for one order line.")
public record LinePacksDTO(
        @NotNull
        @Schema(description = "UUID of the order line.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID lineId,
        @Min(0) @Max(1000)
        @Schema(description = "Number of packs. Must be between 0 and 1000.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int packs) {
}
