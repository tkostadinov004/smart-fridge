package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request body for changing the packs of a pending order. Lines with 0 packs are removed.
 */
@Schema(description = "Request body for changing the packs of a pending order.")
public record EditOrderDTO(
        @NotNull @Valid
        @Schema(description = "New number of packs per line. Lines with 0 packs are removed, lines that are left out stay the same.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<LinePacksDTO> lines) {
}
