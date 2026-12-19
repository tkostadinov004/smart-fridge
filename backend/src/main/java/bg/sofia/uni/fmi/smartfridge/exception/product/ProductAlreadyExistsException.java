package bg.sofia.uni.fmi.smartfridge.exception.product;

import bg.sofia.uni.fmi.smartfridge.exception.AlreadyExistsException;

/**
 * Thrown when a product with the same name is already in the catalog.
 */
public class ProductAlreadyExistsException extends AlreadyExistsException {
    public ProductAlreadyExistsException(String message) {
        super(message);
    }

    public ProductAlreadyExistsException(String message, Throwable cause) {
        super(message, cause);
    }
}
