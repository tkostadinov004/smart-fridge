package bg.smartfridge.response;

import bg.smartfridge.dto.output.UserDetailsDTO;

/**
 * Response body of a successful login or registration.
 */
public record AuthResponse(String token, UserDetailsDTO me) {
}
