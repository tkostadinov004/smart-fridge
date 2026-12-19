package bg.sofia.uni.fmi.smartfridge.response;

import bg.sofia.uni.fmi.smartfridge.dto.output.UserDetailsDTO;

/**
 * Response body of a successful login or registration.
 */
public record AuthResponse(String token, UserDetailsDTO me) {
}
