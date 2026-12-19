package bg.smartfridge.exception.household;

import bg.smartfridge.exception.InvalidRequestException;

/**
 * Thrown when no household has the given invite code.
 */
public class InvalidInviteCodeException extends InvalidRequestException {
    public InvalidInviteCodeException(String message) {
        super(message);
    }

    public InvalidInviteCodeException(String message, Throwable cause) {
        super(message, cause);
    }
}
