package bg.sofia.uni.fmi.smartfridge.exception.auth;

/**
 * Thrown when the user cannot be authenticated. Mapped to 401.
 */
public class AuthException extends RuntimeException {
    public AuthException(String message) {
        super(message);
    }

    public AuthException(String message, Throwable cause) {
        super(message, cause);
    }
}
