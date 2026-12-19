package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request body for changing the packs of a pending order. Lines with 0 packs are removed.
 */
public record EditOrderDTO(
        @NotNull @Valid List<LinePacksDTO> lines) {
}
