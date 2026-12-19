package bg.sofia.uni.fmi.smartfridge.exception.recipe;

import bg.sofia.uni.fmi.smartfridge.exception.NotFoundException;

/**
 * Thrown when a planned use cannot be found.
 */
public class PlanNotFoundException extends NotFoundException {
    public PlanNotFoundException(String message) {
        super(message);
    }

    public PlanNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
