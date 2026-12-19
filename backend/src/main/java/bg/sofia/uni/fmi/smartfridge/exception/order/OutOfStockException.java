package bg.sofia.uni.fmi.smartfridge.exception.order;

/**
 * Thrown when a merchant no longer has enough packs of an offer. Mapped to 409.
 */
public class OutOfStockException extends OrderExecutionException {
    public OutOfStockException(String message) {
        super(message);
    }

    public OutOfStockException(String message, Throwable cause) {
        super(message, cause);
    }
}
