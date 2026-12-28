package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.CreatePlanDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.IngredientDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.SaveRecipeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.IngredientDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.PlanDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.RecipeDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidStateException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.MissingIngredientsException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.PlanNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.RecipeNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.model.recipe.PlanStatus;
import bg.sofia.uni.fmi.smartfridge.model.recipe.PlannedUse;
import bg.sofia.uni.fmi.smartfridge.model.recipe.Recipe;
import bg.sofia.uni.fmi.smartfridge.model.recipe.RecipeIngredient;
import bg.sofia.uni.fmi.smartfridge.repository.PlannedUseRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.repository.RecipeRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.RecipeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ShoppingService;
import bg.sofia.uni.fmi.smartfridge.service.contract.StockService;
import bg.sofia.uni.fmi.smartfridge.service.engine.StockLevel;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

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

@Service
@Transactional
public class RecipeServiceImpl implements RecipeService {

    private final HouseholdGuard guard;
    private final RecipeRepository recipes;
    private final PlannedUseRepository plans;
    private final ProductRepository products;
    private final StockService stock;
    private final FridgeService fridge;
    private final ShoppingService shopping;
    private final Clock clock;

    public RecipeServiceImpl(HouseholdGuard guard, RecipeRepository recipes, PlannedUseRepository plans,
                             ProductRepository products, StockService stock, FridgeService fridge,
                             ShoppingService shopping,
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
    @Override
    public List<RecipeDetailsDTO> list(Long householdId) {
        Map<Long, BigDecimal> available = available(householdId);
        return recipes.findByHouseholdIdOrderByName(householdId).stream().map(recipe -> {
            List<IngredientDetailsDTO> ingredients = recipe.getIngredients().stream()
                .map(ingredient -> new IngredientDetailsDTO(ingredient.getProduct().getId(),
                    ingredient.getProduct().getName(), ingredient.getProduct().getUnit(), ingredient.getQuantity(),
                    available.getOrDefault(ingredient.getProduct().getId(), BigDecimal.ZERO))).toList();
            boolean ready = ingredients.stream().allMatch(item -> item.available().compareTo(item.quantity()) >= 0);
            return new RecipeDetailsDTO(recipe.getId(), recipe.getName(), recipe.getInstructions(), ingredients, ready);
        }).toList();
    }

    @Override
    public void save(AuthUser user, Long recipeId, SaveRecipeDTO request) {
        guard.lock(user.householdId());
        Recipe recipe = recipeId == null ? new Recipe() : find(user, recipeId);
        recipe.setHouseholdId(user.householdId());
        recipe.setName(request.name().trim());
        recipe.setInstructions(request.instructions());
        recipe.getIngredients().clear();
        Set<Long> seen = new HashSet<>();
        for (IngredientDTO item : request.ingredients()) {
            Product product = product(user, item.productId());
            if (!seen.add(product.getId())) {
                throw new InvalidRequestException(ExceptionMessages.Recipe.duplicateIngredient(product.getName()));
            }
            RecipeIngredient ingredient = new RecipeIngredient();
            ingredient.setProduct(product);
            ingredient.setQuantity(item.quantity());
            recipe.addIngredient(ingredient);
        }
        recipes.save(recipe);
    }

    @Override
    public void delete(AuthUser user, Long recipeId) {
        guard.lock(user.householdId());
        Recipe recipe = find(user, recipeId);

        if (plans.existsByRecipeIdAndStatus(recipeId, PlanStatus.PLANNED)) {
            throw new InvalidStateException(ExceptionMessages.Recipe.recipeInUse());
        }

        recipes.delete(recipe);
    }

    @Override
    public void cook(AuthUser user, Long recipeId) {
        guard.lock(user.householdId());
        cook(user, find(user, recipeId));
    }

    @Override
    public void addMissingToList(AuthUser user, Long recipeId) {
        guard.lock(user.householdId());
        Recipe recipe = find(user, recipeId);
        Map<Long, BigDecimal> available = available(user.householdId());
        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            BigDecimal missing = ingredient.getQuantity()
                .subtract(available.getOrDefault(ingredient.getProduct().getId(), BigDecimal.ZERO));
            if (missing.signum() > 0) {
                shopping.put(user, ingredient.getProduct(), missing, "for " + recipe.getName());
            }
        }
    }

    @Transactional(readOnly = true)
    @Override
    public List<PlanDetailsDTO> plans(Long householdId) {
        return plans.findByHouseholdIdAndStatusOrderByPlannedFor(householdId, PlanStatus.PLANNED).stream()
            .map(PlanDetailsDTO::from).toList();
    }

    @Override
    public void plan(AuthUser user, CreatePlanDTO request) {
        guard.lock(user.householdId());
        if (request.plannedFor().isBefore(LocalDate.now(clock))) {
            throw new InvalidRequestException(ExceptionMessages.dateInThePast());
        }
        PlannedUse plan = new PlannedUse();
        plan.setHouseholdId(user.householdId());
        plan.setPlannedFor(request.plannedFor());
        plan.setStatus(PlanStatus.PLANNED);
        plan.setCreatedBy(user.name());

        if (request.recipeId() != null && request.productId() != null) {
            throw new InvalidRequestException(ExceptionMessages.Recipe.ambiguousPlanTarget());
        }
        if (request.recipeId() != null) {
            plan.setRecipe(find(user, request.recipeId()));
        } else if (request.productId() != null && request.quantity() != null) {
            plan.setProduct(product(user, request.productId()));
            plan.setQuantity(request.quantity());
        } else {
            throw new InvalidRequestException(ExceptionMessages.Recipe.noPlanTarget());
        }
        plans.save(plan);
    }

    @Override
    public void completePlan(AuthUser user, Long planId) {
        guard.lock(user.householdId());
        PlannedUse plan = findPlan(user, planId);
        if (plan.getStatus() != PlanStatus.PLANNED) {
            return;
        }
        if (plan.getRecipe() != null) {
            cook(user, plan.getRecipe());
        } else {
            fridge.take(user, plan.getProduct().getId(), plan.getQuantity(), EventType.CONSUMED, "As planned");
        }
        plan.setStatus(PlanStatus.DONE);
    }

    @Override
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
            .filter(item ->
                available.getOrDefault(item.getProduct().getId(), BigDecimal.ZERO).compareTo(item.getQuantity()) < 0)
            .map(item -> item.getProduct().getName()).collect(Collectors.joining(", "));
        if (!missing.isEmpty()) {
            throw new MissingIngredientsException(
                ExceptionMessages.Recipe.missingIngredients(recipe.getName(), missing));
        }
        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            fridge.take(user, ingredient.getProduct().getId(), ingredient.getQuantity(), EventType.CONSUMED,
                "Recipe: " + recipe.getName());
        }
    }

    private Map<Long, BigDecimal> available(Long householdId) {
        return stock.levels(householdId).stream()
            .collect(Collectors.toMap(level -> level.product().getId(), StockLevel::quantity));
    }

    private Product product(AuthUser user, Long productId) {
        return products.findVisibleById(user.householdId(), productId)
            .orElseThrow(() -> new ProductNotFoundException(ExceptionMessages.Product.productNotFound()));
    }

    private Recipe find(AuthUser user, Long recipeId) {
        return recipes.findByIdAndHouseholdId(recipeId, user.householdId())
            .orElseThrow(() -> new RecipeNotFoundException(ExceptionMessages.Recipe.recipeNotFound()));
    }

    private PlannedUse findPlan(AuthUser user, Long planId) {
        return plans.findByIdAndHouseholdId(planId, user.householdId())
            .orElseThrow(() -> new PlanNotFoundException(ExceptionMessages.Recipe.planNotFound()));
    }
}
