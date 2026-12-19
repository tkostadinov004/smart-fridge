package bg.sofia.uni.fmi.smartfridge.exception.household;

import bg.sofia.uni.fmi.smartfridge.exception.NotFoundException;

/**
 * Thrown when a household cannot be found.
 */
public class HouseholdNotFoundException extends NotFoundException {
    public HouseholdNotFoundException(String message) {
        super(message);
    }

    public HouseholdNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
