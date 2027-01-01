package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.CreatePlanDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.SaveRecipeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeChangeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.PlanDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.RecipeDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.RecipeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@Tag(name = "Recipe", description = "Endpoints for recipes and planned meals")
public class RecipeController {

    private final CurrentUser currentUser;
    private final RecipeService recipes;
    private final OrderFlowService flow;

    public RecipeController(CurrentUser currentUser, RecipeService recipes, OrderFlowService flow) {
        this.currentUser = currentUser;
        this.recipes = recipes;
        this.flow = flow;
    }

    @Operation(summary = "Get all recipes",
            description = "Retrieves the recipes of the household and how much of each ingredient is in the fridge.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recipes retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = RecipeDetailsDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping("/recipes")
    public List<RecipeDetailsDTO> list() {
        return recipes.list(currentUser.get().householdId());
    }

    @Operation(summary = "Create recipe", description = "Creates a new recipe.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Recipe created successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid request data or repeated ingredient",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/recipes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void create(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Recipe creation data", required = true, content = @Content)
            @Valid @RequestBody SaveRecipeDTO request) {
        recipes.save(currentUser.get(), null, request);
    }

    @Operation(summary = "Update recipe", description = "Replaces an existing recipe and its ingredients.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Recipe updated successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid request data or repeated ingredient",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Recipe or product not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PutMapping("/recipes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(
            @Parameter(description = "UUID of the recipe", required = true) @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Recipe update data", required = true, content = @Content)
            @Valid @RequestBody SaveRecipeDTO request) {
        recipes.save(currentUser.get(), id, request);
    }

    @Operation(summary = "Delete recipe", description = "Deletes a recipe.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Recipe deleted successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Recipe not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @DeleteMapping("/recipes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @Parameter(description = "UUID of the recipe", required = true) @PathVariable UUID id) {
        recipes.delete(currentUser.get(), id);
    }

    @Operation(summary = "Cook a recipe",
            description = "Takes the ingredients out of the fridge and orders the products that are low.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ingredients taken out successfully",
                    content = @Content(schema = @Schema(implementation = FridgeChangeDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Recipe not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Some ingredients are missing",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/recipes/{id}/cook")
    public FridgeChangeDTO cook(
            @Parameter(description = "UUID of the recipe", required = true) @PathVariable UUID id) {
        AuthUser user = currentUser.get();
        recipes.cook(user, id);
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }

    @Operation(summary = "Add missing ingredients to the shopping list",
            description = "Adds what is not in the fridge for a recipe to the shopping list.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Missing ingredients added successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Recipe not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/recipes/{id}/missing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addMissing(
            @Parameter(description = "UUID of the recipe", required = true) @PathVariable UUID id) {
        recipes.addMissingToList(currentUser.get(), id);
    }

    @Operation(summary = "Get all plans", description = "Retrieves the open plans of the household, ordered by date.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Plans retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = PlanDetailsDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping("/plans")
    public List<PlanDetailsDTO> plans() {
        return recipes.plans(currentUser.get().householdId());
    }

    @Operation(summary = "Create plan", description = "Plans a recipe, or a quantity of a product, for a date.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Plan created successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid request data, a date in the past or nothing to plan",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Recipe or product not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void plan(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Plan creation data", required = true, content = @Content)
            @Valid @RequestBody CreatePlanDTO request) {
        recipes.plan(currentUser.get(), request);
    }

    @Operation(summary = "Complete a plan",
            description = "Takes the planned products out of the fridge and orders the products that are low.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Plan completed successfully",
                    content = @Content(schema = @Schema(implementation = FridgeChangeDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Plan not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Some products are missing",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/plans/{id}/done")
    public FridgeChangeDTO complete(
            @Parameter(description = "UUID of the plan", required = true) @PathVariable UUID id) {
        AuthUser user = currentUser.get();
        recipes.completePlan(user, id);
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }

    @Operation(summary = "Cancel a plan", description = "Cancels an open plan.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Plan cancelled successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Plan not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @DeleteMapping("/plans/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelPlan(
            @Parameter(description = "UUID of the plan", required = true) @PathVariable UUID id) {
        recipes.cancelPlan(currentUser.get(), id);
    }
}
