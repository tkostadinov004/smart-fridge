package bg.smartfridge.exception.fridge;

import bg.smartfridge.exception.InvalidStateException;

/**
 * Thrown when the fridge has less of a product than requested.
 */
public class InsufficientFridgeStockException extends InvalidStateException {
    public InsufficientFridgeStockException(String message) {
        super(message);
    }

    public InsufficientFridgeStockException(String message, Throwable cause) {
        super(message, cause);
    }
}
