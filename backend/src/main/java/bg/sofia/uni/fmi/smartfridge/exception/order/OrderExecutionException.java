package bg.sofia.uni.fmi.smartfridge.exception.order;

/**
 * Thrown when placing an order fails. The failure is recorded on the order and the user is notified.
 */
public abstract class OrderExecutionException extends RuntimeException {
    protected OrderExecutionException(String message) {
        super(message);
    }

    protected OrderExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
