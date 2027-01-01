package bg.sofia.uni.fmi.smartfridge.dto.input.policy;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Request body for consenting to automatic payments.
 */
@Schema(description = "Request body for consenting to automatic payments.")
public record GiveMandateDTO(
        @NotBlank(message = ValidationConstants.CONFIRM_PASSWORD)
        @Schema(description = "Password of the logged-in user, as confirmation. Must not be blank.",
                requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1)
        String password) {
}
