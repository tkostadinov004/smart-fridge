package bg.sofia.uni.fmi.smartfridge.exception.auth;

/**
 * Thrown when the email or password is wrong.
 */
public class WrongCredentialsException extends AuthException {
    public WrongCredentialsException(String message) {
        super(message);
    }

    public WrongCredentialsException(String message, Throwable cause) {
        super(message, cause);
    }
}
