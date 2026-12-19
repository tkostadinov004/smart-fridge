package bg.sofia.uni.fmi.smartfridge.exception.order;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidStateException;

/**
 * Thrown when an order is not in a status that allows the operation.
 */
public class InvalidOrderStateException extends InvalidStateException {
    public InvalidOrderStateException(String message) {
        super(message);
    }

    public InvalidOrderStateException(String message, Throwable cause) {
        super(message, cause);
    }
}
