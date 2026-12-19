package bg.sofia.uni.fmi.smartfridge.exception;

/**
 * Thrown when a record with the same identity already exists. Mapped to 409.
 */
public class AlreadyExistsException extends RuntimeException {
    public AlreadyExistsException(String message) {
        super(message);
    }

    public AlreadyExistsException(String message, Throwable cause) {
        super(message, cause);
    }
}
