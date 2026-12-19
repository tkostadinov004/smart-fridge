package bg.smartfridge.exception.auth;

import bg.smartfridge.exception.ForbiddenOperationException;

/**
 * Thrown when the password confirming a sensitive change is wrong.
 */
public class WrongPasswordException extends ForbiddenOperationException {
    public WrongPasswordException(String message) {
        super(message);
    }

    public WrongPasswordException(String message, Throwable cause) {
        super(message, cause);
    }
}
