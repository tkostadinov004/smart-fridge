package bg.smartfridge.service;

import bg.smartfridge.domain.EventType;
import bg.smartfridge.domain.PlanStatus;
import bg.smartfridge.domain.PlannedUse;
import bg.smartfridge.domain.Product;
import bg.smartfridge.domain.Recipe;
import bg.smartfridge.domain.RecipeIngredient;
import bg.smartfridge.repo.PlannedUseRepository;
import bg.smartfridge.repo.ProductRepository;
import bg.smartfridge.repo.RecipeRepository;
import bg.smartfridge.security.AuthUser;
import bg.smartfridge.web.Requests;
import bg.smartfridge.web.Views;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Рецепти и планирана консумация. Готвенето вади всички съставки наведнъж или никоя. */
@Service
@Transactional
public class RecipeService {

    private final HouseholdGuard guard;
    private final RecipeRepository recipes;
    private final PlannedUseRepository plans;
    private final ProductRepository products;
    private final StockService stock;
    private final FridgeService fridge;
    private final ShoppingService shopping;
    private final Clock clock;

    public RecipeService(HouseholdGuard guard, RecipeRepository recipes, PlannedUseRepository plans,
                         ProductRepository products, StockService stock, FridgeService fridge, ShoppingService shopping,
                         Clock clock) {
        this.guard = guard;
        this.recipes = recipes;
        this.plans = plans;
        this.products = products;
        this.stock = stock;
        this.fridge = fridge;
        this.shopping = shopping;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Views.RecipeView> list(Long householdId) {
        Map<Long, BigDecimal> available = available(householdId);
        return recipes.findByHouseholdIdOrderByName(householdId).stream().map(recipe -> {
            List<Views.IngredientView> ingredients = recipe.getIngredients().stream()
                    .map(ingredient -> new Views.IngredientView(ingredient.getProduct().getId(),
                            ingredient.getProduct().getName(), ingredient.getProduct().getUnit(), ingredient.getQuantity(),
                            available.getOrDefault(ingredient.getProduct().getId(), BigDecimal.ZERO))).toList();
            boolean ready = ingredients.stream().allMatch(item -> item.available().compareTo(item.quantity()) >= 0);
            return new Views.RecipeView(recipe.getId(), recipe.getName(), recipe.getInstructions(), ingredients, ready);
        }).toList();
    }

    /** @param recipeId null създава нова рецепта */
    public void save(AuthUser user, Long recipeId, Requests.SaveRecipe request) {
        guard.lock(user.householdId());
        Recipe recipe = recipeId == null ? new Recipe() : find(user, recipeId);
        recipe.setHouseholdId(user.householdId());
        recipe.setName(request.name().trim());
        recipe.setInstructions(request.instructions());
        recipe.getIngredients().clear();
        Set<Long> seen = new HashSet<>();
        for (Requests.Ingredient item : request.ingredients()) {
            Product product = product(user, item.productId());
            if (!seen.add(product.getId())) {
                throw BusinessException.invalid("„" + product.getName() + "“ е добавен два пъти.");
            }
            RecipeIngredient ingredient = new RecipeIngredient();
            ingredient.setProduct(product);
            ingredient.setQuantity(item.quantity());
            recipe.addIngredient(ingredient);
        }
        recipes.save(recipe);
    }

    public void delete(AuthUser user, Long recipeId) {
        guard.lock(user.householdId());
        Recipe recipe = find(user, recipeId);
        recipes.delete(recipe);
    }

    public void cook(AuthUser user, Long recipeId) {
        guard.lock(user.householdId());
        cook(user, find(user, recipeId));
    }

    /** Добавя в списъка само това, което не достига за рецептата. */
    public void addMissingToList(AuthUser user, Long recipeId) {
        guard.lock(user.householdId());
        Recipe recipe = find(user, recipeId);
        Map<Long, BigDecimal> available = available(user.householdId());
        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            BigDecimal missing = ingredient.getQuantity()
                    .subtract(available.getOrDefault(ingredient.getProduct().getId(), BigDecimal.ZERO));
            if (missing.signum() > 0) {
                shopping.put(user, ingredient.getProduct(), missing, "за " + recipe.getName());
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Views.PlanView> plans(Long householdId) {
        return plans.findByHouseholdIdAndStatusOrderByPlannedFor(householdId, PlanStatus.PLANNED).stream()
                .map(plan -> plan.getRecipe() != null
                        ? new Views.PlanView(plan.getId(), plan.getRecipe().getId(), null, plan.getRecipe().getName(), null,
                        null, plan.getPlannedFor(), plan.getCreatedBy())
                        : new Views.PlanView(plan.getId(), null, plan.getProduct().getId(), plan.getProduct().getName(),
                        plan.getQuantity(), plan.getProduct().getUnit(), plan.getPlannedFor(), plan.getCreatedBy()))
                .toList();
    }

    public void plan(AuthUser user, Requests.Plan request) {
        guard.lock(user.householdId());
        if (request.plannedFor().isBefore(LocalDate.now(clock))) {
            throw BusinessException.invalid("Изберете днешна или бъдеща дата.");
        }
        PlannedUse plan = new PlannedUse();
        plan.setHouseholdId(user.householdId());
        plan.setPlannedFor(request.plannedFor());
        plan.setStatus(PlanStatus.PLANNED);
        plan.setCreatedBy(user.name());
        if (request.recipeId() != null) {
            plan.setRecipe(find(user, request.recipeId()));
        } else if (request.productId() != null && request.quantity() != null) {
            plan.setProduct(product(user, request.productId()));
            plan.setQuantity(request.quantity());
        } else {
            throw BusinessException.invalid("Изберете рецепта или продукт с количество.");
        }
        plans.save(plan);
    }

    public void completePlan(AuthUser user, Long planId) {
        guard.lock(user.householdId());
        PlannedUse plan = findPlan(user, planId);
        if (plan.getStatus() != PlanStatus.PLANNED) {
            return;
        }
        if (plan.getRecipe() != null) {
            cook(user, plan.getRecipe());
        } else {
            fridge.take(user, plan.getProduct().getId(), plan.getQuantity(), EventType.CONSUMED, "По план");
        }
        plan.setStatus(PlanStatus.DONE);
    }

    public void cancelPlan(AuthUser user, Long planId) {
        guard.lock(user.householdId());
        PlannedUse plan = findPlan(user, planId);
        if (plan.getStatus() == PlanStatus.PLANNED) {
            plan.setStatus(PlanStatus.CANCELLED);
        }
    }

    private void cook(AuthUser user, Recipe recipe) {
        Map<Long, BigDecimal> available = available(user.householdId());
        String missing = recipe.getIngredients().stream()
                .filter(item -> available.getOrDefault(item.getProduct().getId(), BigDecimal.ZERO).compareTo(item.getQuantity()) < 0)
                .map(item -> item.getProduct().getName()).collect(Collectors.joining(", "));
        if (!missing.isEmpty()) {
            throw BusinessException.conflict("За „" + recipe.getName() + "“ не достигат: " + missing + ".");
        }
        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            fridge.take(user, ingredient.getProduct().getId(), ingredient.getQuantity(), EventType.CONSUMED,
                    "Рецепта: " + recipe.getName());
        }
    }

    private Map<Long, BigDecimal> available(Long householdId) {
        return stock.levels(householdId).stream()
                .collect(Collectors.toMap(level -> level.product().getId(), StockLevel::quantity));
    }

    private Product product(AuthUser user, Long productId) {
        return products.findVisibleById(user.householdId(), productId)
                .orElseThrow(() -> BusinessException.notFound("Продуктът"));
    }

    private Recipe find(AuthUser user, Long recipeId) {
        return recipes.findByIdAndHouseholdId(recipeId, user.householdId())
                .orElseThrow(() -> BusinessException.notFound("Рецептата"));
    }

    private PlannedUse findPlan(AuthUser user, Long planId) {
        return plans.findByIdAndHouseholdId(planId, user.householdId())
                .orElseThrow(() -> BusinessException.notFound("Планът"));
    }
}
