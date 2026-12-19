package bg.sofia.uni.fmi.smartfridge.exception.product;

import bg.sofia.uni.fmi.smartfridge.exception.NotFoundException;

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
