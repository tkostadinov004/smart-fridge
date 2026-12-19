package bg.sofia.uni.fmi.smartfridge.exception.household;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;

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
