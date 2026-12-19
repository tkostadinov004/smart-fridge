package bg.smartfridge.exception.order;

import bg.smartfridge.exception.InvalidStateException;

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
