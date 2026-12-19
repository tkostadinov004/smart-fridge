package bg.sofia.uni.fmi.smartfridge.exception.shopping;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidStateException;

/**
 * Thrown when a shopping list item that is already in an order is removed.
 */
public class ShoppingItemAlreadyOrderedException extends InvalidStateException {
    public ShoppingItemAlreadyOrderedException(String message) {
        super(message);
    }

    public ShoppingItemAlreadyOrderedException(String message, Throwable cause) {
        super(message, cause);
    }
}
