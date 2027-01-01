package bg.sofia.uni.fmi.smartfridge.dto.input.auth;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Request body for logging in.
 */
@Schema(description = "Request body for logging in a user.")
public record UserLoginDTO(
        @NotBlank(message = ValidationConstants.Auth.BLANK_EMAIL)
        @Schema(description = "Email of the user. Must not be blank.",
                requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1)
        String email,
        @NotBlank(message = ValidationConstants.Auth.BLANK_PASSWORD)
        @Schema(description = "Password of the user. Must not be blank.",
                requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1)
        String password) {
}
