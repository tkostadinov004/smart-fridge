package bg.smartfridge.exception.product;

import bg.smartfridge.exception.NotFoundException;

/**
 * Thrown when a product cannot be found.
 */
public class ProductNotFoundException extends NotFoundException {
    public ProductNotFoundException(String message) {
        super(message);
    }

    public ProductNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
