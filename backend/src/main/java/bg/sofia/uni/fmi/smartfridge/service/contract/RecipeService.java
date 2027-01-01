package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.CreatePlanDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.SaveRecipeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.PlanDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.RecipeDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.MissingIngredientsException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.PlanNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.RecipeNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for recipes and planned uses.
 */
public interface RecipeService {
    /**
     * Returns the recipes of the household and whether the fridge has everything for each.
     *
     * @param householdId the id of the household
     * @return a list of {@link RecipeDetailsDTO}
     */
    List<RecipeDetailsDTO> list(UUID householdId);

    /**
     * Creates or updates a recipe.
     *
     * @param user     the logged-in user
     * @param recipeId the id of the recipe, or {@code null} to create one
     * @param dto      the {@link SaveRecipeDTO} containing the recipe
     * @throws RecipeNotFoundException  if the recipe does not belong to the household
     * @throws ProductNotFoundException if an ingredient is not visible to the household
     * @throws InvalidRequestException  if a product is added twice
     */
    void save(AuthUser user, UUID recipeId, SaveRecipeDTO dto);

    /**
     * Deletes a recipe.
     *
     * @param user     the logged-in user
     * @param recipeId the id of the recipe
     * @throws RecipeNotFoundException if the recipe does not belong to the household
     */
    void delete(AuthUser user, UUID recipeId);

    /**
     * Takes the ingredients of a recipe out of the fridge.
     *
     * @param user     the logged-in user
     * @param recipeId the id of the recipe
     * @throws RecipeNotFoundException     if the recipe does not belong to the household
     * @throws MissingIngredientsException if the fridge does not have all ingredients
     */
    void cook(AuthUser user, UUID recipeId);

    /**
     * Adds what is missing for a recipe to the shopping list.
     *
     * @param user     the logged-in user
     * @param recipeId the id of the recipe
     * @throws RecipeNotFoundException if the recipe does not belong to the household
     */
    void addMissingToList(AuthUser user, UUID recipeId);

    /**
     * Returns the planned uses that are not done or cancelled.
     *
     * @param householdId the id of the household
     * @return a list of {@link PlanDetailsDTO}
     */
    List<PlanDetailsDTO> plans(UUID householdId);

    /**
     * Plans a recipe, or a quantity of a product, for a date.
     *
     * @param user the logged-in user
     * @param dto  the {@link CreatePlanDTO} containing the plan
     * @throws InvalidRequestException if the date is in the past or neither a recipe nor a product is given
     */
    void plan(AuthUser user, CreatePlanDTO dto);

    /**
     * Marks a plan as done and takes its products out of the fridge.
     *
     * @param user   the logged-in user
     * @param planId the id of the plan
     * @throws PlanNotFoundException if the plan does not belong to the household
     */
    void completePlan(AuthUser user, UUID planId);

    /**
     * Cancels a plan.
     *
     * @param user   the logged-in user
     * @param planId the id of the plan
     * @throws PlanNotFoundException if the plan does not belong to the household
     */
    void cancelPlan(AuthUser user, UUID planId);
}
