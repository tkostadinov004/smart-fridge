package bg.sofia.uni.fmi.smartfridge.dto.input.auth;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for logging in.
 */
public record UserLoginDTO(
        @NotBlank(message = ValidationConstants.Auth.BLANK_EMAIL) String email,
        @NotBlank(message = ValidationConstants.Auth.BLANK_PASSWORD) String password) {
}
