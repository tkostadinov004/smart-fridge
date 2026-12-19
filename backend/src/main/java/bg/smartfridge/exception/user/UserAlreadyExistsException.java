package bg.smartfridge.exception.user;

import bg.smartfridge.exception.AlreadyExistsException;

/**
 * Thrown when an account with the same email already exists.
 */
public class UserAlreadyExistsException extends AlreadyExistsException {
    public UserAlreadyExistsException(String message) {
        super(message);
    }

    public UserAlreadyExistsException(String message, Throwable cause) {
        super(message, cause);
    }
}
