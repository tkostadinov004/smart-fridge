package bg.sofia.uni.fmi.smartfridge.dto.input.auth;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request body for creating an account, either with a new household or by joining one with an invite code.
 */
public record UserRegisterDTO(
        @NotBlank(message = ValidationConstants.Auth.BLANK_NAME) @Size(max = 80) String name,
        @NotBlank(message = ValidationConstants.Auth.BLANK_EMAIL) @Size(max = 200)
        @Pattern(regexp = ValidationConstants.Auth.EMAIL_REGEX, message = ValidationConstants.Auth.INVALID_EMAIL) String email,
        @NotNull(message = ValidationConstants.Auth.BLANK_PASSWORD)
        @Size(min = 8, max = 72, message = ValidationConstants.Auth.LENGTH_PASSWORD) String password,
        @Size(max = 120) String householdName,
        @Size(max = 300) String address,
        @Size(max = 12) String inviteCode,
        boolean sampleData) {
}
