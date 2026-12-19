package bg.sofia.uni.fmi.smartfridge.exception;

/**
 * Thrown when a record does not exist or does not belong to the user's household. Mapped to 404.
 */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }

    public NotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
