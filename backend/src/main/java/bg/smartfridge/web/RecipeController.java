package bg.smartfridge.web;

import bg.smartfridge.security.AuthUser;
import bg.smartfridge.security.CurrentUser;
import bg.smartfridge.service.OrderFlow;
import bg.smartfridge.service.RecipeService;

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

/** Рецепти и планирана консумация. */
@RestController
@RequestMapping("/api")
public class RecipeController {

    private final CurrentUser currentUser;
    private final RecipeService recipes;
    private final OrderFlow flow;

    public RecipeController(CurrentUser currentUser, RecipeService recipes, OrderFlow flow) {
        this.currentUser = currentUser;
        this.recipes = recipes;
        this.flow = flow;
    }

    @GetMapping("/recipes")
    public List<Views.RecipeView> list() {
        return recipes.list(currentUser.get().householdId());
    }

    @PostMapping("/recipes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void create(@Valid @RequestBody Requests.SaveRecipe request) {
        recipes.save(currentUser.get(), null, request);
    }

    @PutMapping("/recipes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable Long id, @Valid @RequestBody Requests.SaveRecipe request) {
        recipes.save(currentUser.get(), id, request);
    }

    @DeleteMapping("/recipes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        recipes.delete(currentUser.get(), id);
    }

    @PostMapping("/recipes/{id}/cook")
    public Views.FridgeChange cook(@PathVariable Long id) {
        AuthUser user = currentUser.get();
        recipes.cook(user, id);
        return new Views.FridgeChange(flow.checkStock(user.householdId()));
    }

    @PostMapping("/recipes/{id}/missing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addMissing(@PathVariable Long id) {
        recipes.addMissingToList(currentUser.get(), id);
    }

    @GetMapping("/plans")
    public List<Views.PlanView> plans() {
        return recipes.plans(currentUser.get().householdId());
    }

    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void plan(@Valid @RequestBody Requests.Plan request) {
        recipes.plan(currentUser.get(), request);
    }

    @PostMapping("/plans/{id}/done")
    public Views.FridgeChange complete(@PathVariable Long id) {
        AuthUser user = currentUser.get();
        recipes.completePlan(user, id);
        return new Views.FridgeChange(flow.checkStock(user.householdId()));
    }

    @DeleteMapping("/plans/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelPlan(@PathVariable Long id) {
        recipes.cancelPlan(currentUser.get(), id);
    }
}
