package bg.sofia.uni.fmi.smartfridge.exception.payment;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;

/**
 * Thrown when an unknown card is chosen.
 */
public class InvalidCardException extends InvalidRequestException {
    public InvalidCardException(String message) {
        super(message);
    }

    public InvalidCardException(String message, Throwable cause) {
        super(message, cause);
    }
}
