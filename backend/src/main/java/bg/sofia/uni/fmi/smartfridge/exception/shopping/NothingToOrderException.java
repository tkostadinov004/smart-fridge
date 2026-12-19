package bg.sofia.uni.fmi.smartfridge.exception.shopping;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidStateException;

/**
 * Thrown when the shopping list cannot be turned into an order.
 */
public class NothingToOrderException extends InvalidStateException {
    public NothingToOrderException(String message) {
        super(message);
    }

    public NothingToOrderException(String message, Throwable cause) {
        super(message, cause);
    }
}
