package bg.sofia.uni.fmi.smartfridge.exception.order;

import bg.sofia.uni.fmi.smartfridge.exception.NotFoundException;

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
