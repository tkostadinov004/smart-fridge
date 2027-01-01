package bg.sofia.uni.fmi.smartfridge.response;

import bg.sofia.uni.fmi.smartfridge.dto.output.UserDetailsDTO;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response body of a successful login or registration.
 */
@Schema(description = "Response body of a successful login or registration.")
public record AuthResponse(
        @Schema(description = "JWT access token, to be sent as a bearer token.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String token,
        @Schema(description = "Details of the logged-in user.", requiredMode = Schema.RequiredMode.REQUIRED)
        UserDetailsDTO me) {
}
