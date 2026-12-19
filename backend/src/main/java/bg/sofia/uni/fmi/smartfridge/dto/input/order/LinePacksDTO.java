package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Number of packs for one order line.
 */
public record LinePacksDTO(
        @NotNull Long lineId,
        @Min(0) @Max(1000) int packs) {
}
