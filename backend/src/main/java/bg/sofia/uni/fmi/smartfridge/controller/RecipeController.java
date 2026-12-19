package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.CreatePlanDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.SaveRecipeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeChangeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.PlanDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.RecipeDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.RecipeService;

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

@RestController
@RequestMapping("/api")
public class RecipeController {

    private final CurrentUser currentUser;
    private final RecipeService recipes;
    private final OrderFlowService flow;

    public RecipeController(CurrentUser currentUser, RecipeService recipes, OrderFlowService flow) {
        this.currentUser = currentUser;
        this.recipes = recipes;
        this.flow = flow;
    }

    @GetMapping("/recipes")
    public List<RecipeDetailsDTO> list() {
        return recipes.list(currentUser.get().householdId());
    }

    @PostMapping("/recipes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void create(@Valid @RequestBody SaveRecipeDTO request) {
        recipes.save(currentUser.get(), null, request);
    }

    @PutMapping("/recipes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable Long id, @Valid @RequestBody SaveRecipeDTO request) {
        recipes.save(currentUser.get(), id, request);
    }

    @DeleteMapping("/recipes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        recipes.delete(currentUser.get(), id);
    }

    @PostMapping("/recipes/{id}/cook")
    public FridgeChangeDTO cook(@PathVariable Long id) {
        AuthUser user = currentUser.get();
        recipes.cook(user, id);
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }

    @PostMapping("/recipes/{id}/missing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addMissing(@PathVariable Long id) {
        recipes.addMissingToList(currentUser.get(), id);
    }

    @GetMapping("/plans")
    public List<PlanDetailsDTO> plans() {
        return recipes.plans(currentUser.get().householdId());
    }

    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void plan(@Valid @RequestBody CreatePlanDTO request) {
        recipes.plan(currentUser.get(), request);
    }

    @PostMapping("/plans/{id}/done")
    public FridgeChangeDTO complete(@PathVariable Long id) {
        AuthUser user = currentUser.get();
        recipes.completePlan(user, id);
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }

    @DeleteMapping("/plans/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelPlan(@PathVariable Long id) {
        recipes.cancelPlan(currentUser.get(), id);
    }
}
