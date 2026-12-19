package bg.smartfridge.exception.auth;

import bg.smartfridge.exception.ForbiddenOperationException;

/**
 * Thrown when a household member tries an operation reserved for the owner.
 */
public class NotHouseholdOwnerException extends ForbiddenOperationException {
    public NotHouseholdOwnerException(String message) {
        super(message);
    }

    public NotHouseholdOwnerException(String message, Throwable cause) {
        super(message, cause);
    }
}
