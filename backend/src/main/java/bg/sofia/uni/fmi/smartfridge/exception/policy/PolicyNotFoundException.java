package bg.sofia.uni.fmi.smartfridge.exception.policy;

import bg.sofia.uni.fmi.smartfridge.exception.NotFoundException;

/**
 * Thrown when a household policy cannot be found.
 */
public class PolicyNotFoundException extends NotFoundException {
    public PolicyNotFoundException(String message) {
        super(message);
    }

    public PolicyNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
