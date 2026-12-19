package bg.sofia.uni.fmi.smartfridge.exception.fridge;

import bg.sofia.uni.fmi.smartfridge.exception.NotFoundException;

/**
 * Thrown when a fridge batch cannot be found.
 */
public class BatchNotFoundException extends NotFoundException {
    public BatchNotFoundException(String message) {
        super(message);
    }

    public BatchNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
