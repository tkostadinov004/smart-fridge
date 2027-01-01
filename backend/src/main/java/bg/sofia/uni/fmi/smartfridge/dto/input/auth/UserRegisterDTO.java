package bg.sofia.uni.fmi.smartfridge.dto.input.auth;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request body for creating an account, either with a new household or by joining one with an invite code.
 */
@Schema(description = "Request body for creating an account, either with a new household or by joining one with an invite code.")
public record UserRegisterDTO(
        @NotBlank(message = ValidationConstants.Auth.BLANK_NAME) @Size(max = 80)
        @Schema(description = "Display name of the user. Must not be blank and must be at most 80 characters.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 80, minLength = 1)
        String name,
        @NotBlank(message = ValidationConstants.Auth.BLANK_EMAIL) @Size(max = 200)
        @Pattern(regexp = ValidationConstants.Auth.EMAIL_REGEX, message = ValidationConstants.Auth.INVALID_EMAIL)
        @Schema(description = "Email of the user. Must be a valid and unused address of at most 200 characters.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 200, minLength = 1, example = "maria@example.com")
        String email,
        @NotNull(message = ValidationConstants.Auth.BLANK_PASSWORD)
        @Size(min = 8, max = 72, message = ValidationConstants.Auth.LENGTH_PASSWORD)
        @Schema(description = "Password of the user. Must be between 8 and 72 characters.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 72, minLength = 8)
        String password,
        @Size(max = 120)
        @Schema(description = "Name of the new household. Required without an invite code. Maximum 120 characters.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 120)
        String householdName,
        @Size(max = 300)
        @Schema(description = "Delivery address of the new household. Required without an invite code. Maximum 300 characters.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 300)
        String address,
        @Size(max = 12)
        @Schema(description = "Invite code of an existing household. When present, the user joins that household as a member. Maximum 12 characters.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 12)
        String inviteCode,
        @Schema(description = "Whether to fill the new household with sample products, rules and recipes. Ignored when joining. Defaults to false.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        boolean sampleData) {
}
