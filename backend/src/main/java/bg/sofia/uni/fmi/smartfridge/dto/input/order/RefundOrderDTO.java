package bg.sofia.uni.fmi.smartfridge.dto.input.order;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request body for returning packs of a delivered order.
 */
@Schema(description = "Request body for returning packs of a delivered order.")
public record RefundOrderDTO(
        @NotNull @Valid
        @Schema(description = "Packs to return per line. Lines that are left out are not returned.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<LinePacksDTO> lines,
        @NotBlank(message = ValidationConstants.Order.BLANK_REFUND_REASON) @Size(max = 200)
        @Schema(description = "Reason for the return. Must not be blank and must be at most 200 characters.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 200, minLength = 1)
        String reason,
        @NotBlank @Size(max = 60)
        @Schema(description = "Unique key of the request, chosen by the client. Repeating a request with the same key has no further effect. Must not be blank and must be at most 60 characters.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 60, minLength = 1)
        String requestId) {
}
