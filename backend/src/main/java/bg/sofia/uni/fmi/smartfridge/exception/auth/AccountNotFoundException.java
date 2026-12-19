package bg.sofia.uni.fmi.smartfridge.exception.auth;

/**
 * Thrown when the account of a valid token no longer exists.
 */
public class AccountNotFoundException extends AuthException {
    public AccountNotFoundException(String message) {
        super(message);
    }

    public AccountNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
