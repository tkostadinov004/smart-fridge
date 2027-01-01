package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request body for confirming a delivery. Lines that are left out count as fully delivered.
 */
@Schema(description = "Request body for confirming a delivery.")
public record DeliverOrderDTO(
        @NotNull @Valid
        @Schema(description = "Packs that were actually delivered. Lines that are left out count as fully delivered.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<LinePacksDTO> lines) {
}
