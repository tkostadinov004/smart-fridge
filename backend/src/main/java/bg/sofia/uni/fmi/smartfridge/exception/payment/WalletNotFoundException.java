package bg.sofia.uni.fmi.smartfridge.exception.payment;

import bg.sofia.uni.fmi.smartfridge.exception.NotFoundException;

/**
 * Thrown when a household wallet cannot be found.
 */
public class WalletNotFoundException extends NotFoundException {
    public WalletNotFoundException(String message) {
        super(message);
    }

    public WalletNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
