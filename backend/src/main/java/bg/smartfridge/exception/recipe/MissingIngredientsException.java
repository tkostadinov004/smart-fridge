package bg.smartfridge.exception.recipe;

import bg.smartfridge.exception.InvalidStateException;

/**
 * Thrown when the fridge does not have all ingredients of a recipe.
 */
public class MissingIngredientsException extends InvalidStateException {
    public MissingIngredientsException(String message) {
        super(message);
    }

    public MissingIngredientsException(String message, Throwable cause) {
        super(message, cause);
    }
}
