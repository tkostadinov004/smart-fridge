package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request body for returning packs of a delivered order.
 */
public record RefundOrderDTO(
        @NotNull @Valid List<LinePacksDTO> lines,
        @NotBlank(message = ValidationConstants.Order.BLANK_REFUND_REASON) @Size(max = 200) String reason,
        @NotBlank @Size(max = 60) String requestId) {
}
