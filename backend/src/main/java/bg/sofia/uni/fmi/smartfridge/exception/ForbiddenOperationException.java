package bg.sofia.uni.fmi.smartfridge.exception;

/**
 * Thrown when the user is not allowed to perform an operation. Mapped to 403.
 */
public class ForbiddenOperationException extends RuntimeException {
    public ForbiddenOperationException(String message) {
        super(message);
    }

    public ForbiddenOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
