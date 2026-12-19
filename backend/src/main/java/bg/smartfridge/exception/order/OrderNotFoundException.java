package bg.smartfridge.exception.order;

import bg.smartfridge.exception.NotFoundException;

/**
 * Thrown when an order cannot be found.
 */
public class OrderNotFoundException extends NotFoundException {
    public OrderNotFoundException(String message) {
        super(message);
    }

    public OrderNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
