package bg.sofia.uni.fmi.smartfridge.exception;

/**
 * Thrown when a request is well-formed but breaks a business rule. Mapped to 400.
 */
public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message);
    }

    public InvalidRequestException(String message, Throwable cause) {
        super(message, cause);
    }
}
