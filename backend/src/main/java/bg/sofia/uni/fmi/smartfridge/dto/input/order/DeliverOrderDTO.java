package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request body for confirming a delivery. Lines that are left out count as fully delivered.
 */
public record DeliverOrderDTO(
        @NotNull @Valid List<LinePacksDTO> lines) {
}
