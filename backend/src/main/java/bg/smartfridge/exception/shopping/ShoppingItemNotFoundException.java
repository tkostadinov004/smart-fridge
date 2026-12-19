package bg.smartfridge.exception.shopping;

import bg.smartfridge.exception.NotFoundException;

/**
 * Thrown when a shopping list item cannot be found.
 */
public class ShoppingItemNotFoundException extends NotFoundException {
    public ShoppingItemNotFoundException(String message) {
        super(message);
    }

    public ShoppingItemNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
