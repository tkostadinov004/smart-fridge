package bg.sofia.uni.fmi.smartfridge.exception.payment;

import bg.sofia.uni.fmi.smartfridge.exception.order.OrderExecutionException;

/**
 * Thrown when the wallet or the card cannot pay for an order. Mapped to 402.
 */
public class PaymentDeclinedException extends OrderExecutionException {
    public PaymentDeclinedException(String message) {
        super(message);
    }

    public PaymentDeclinedException(String message, Throwable cause) {
        super(message, cause);
    }
}
