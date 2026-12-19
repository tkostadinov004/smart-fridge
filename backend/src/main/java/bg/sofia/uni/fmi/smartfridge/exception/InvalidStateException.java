package bg.sofia.uni.fmi.smartfridge.exception;

/**
 * Thrown when an operation is not allowed in the current state of a record. Mapped to 409.
 */
public class InvalidStateException extends RuntimeException {
    public InvalidStateException(String message) {
        super(message);
    }

    public InvalidStateException(String message, Throwable cause) {
        super(message, cause);
    }
}
