package bg.sofia.uni.fmi.smartfridge.exception.recipe;

import bg.sofia.uni.fmi.smartfridge.exception.NotFoundException;

/**
 * Thrown when a recipe cannot be found.
 */
public class RecipeNotFoundException extends NotFoundException {
    public RecipeNotFoundException(String message) {
        super(message);
    }

    public RecipeNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
