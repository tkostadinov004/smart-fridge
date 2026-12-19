package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.model.recipe.Recipe;
import bg.sofia.uni.fmi.smartfridge.model.recipe.RecipeIngredient;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.repository.RecipeRepository;
import bg.sofia.uni.fmi.smartfridge.repository.StockRuleRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PaymentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.SampleDataService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class SampleDataServiceImpl implements SampleDataService {

    private final ProductRepository products;
    private final StockRuleRepository rules;
    private final RecipeRepository recipes;
    private final FridgeService fridge;
    private final PaymentService payments;
    private final Clock clock;

    public SampleDataServiceImpl(ProductRepository products, StockRuleRepository rules, RecipeRepository recipes,
                                 FridgeService fridge, PaymentService payments, Clock clock) {
        this.products = products;
        this.rules = rules;
        this.recipes = recipes;
        this.fridge = fridge;
        this.payments = payments;
        this.clock = clock;
    }

    @Override
    public void fill(AuthUser user) {
        Map<String, Product> catalog = products.findVisible(user.householdId()).stream()
                .collect(Collectors.toMap(Product::getName, Function.identity()));

        put(user, catalog.get("Fresh milk"), "2", "White Meadow", 5);
        put(user, catalog.get("Yogurt"), "4", "Forest Dale", 12);
        put(user, catalog.get("White cheese"), "0.6", "Old Barn", 20);
        put(user, catalog.get("Butter"), "1", "White Meadow", 40);
        put(user, catalog.get("Eggs"), "8", "Happy Hen", 14);
        put(user, catalog.get("Chicken fillet"), "0.5", "Rhodope Farm", 1);
        put(user, catalog.get("Tomatoes"), "1.2", "The Field", 4);
        put(user, catalog.get("Cucumbers"), "0.8", "The Field", 5);
        put(user, catalog.get("Bread"), "1", "Warm Oven", 2);
        put(user, catalog.get("Orange juice"), "1", "Juicy Day", 20);
        put(user, catalog.get("Spaghetti"), "0.5", "The Mill", 300);
        put(user, catalog.get("Tomato purée"), "0.5", "Plovdiv Garden", 200);

        rule(user, catalog.get("Fresh milk"), "1", RefillMode.UP_TO, "3");
        rule(user, catalog.get("Eggs"), "4", RefillMode.FIXED, "10");
        rule(user, catalog.get("Yogurt"), "2", RefillMode.UP_TO, "6");
        rule(user, catalog.get("Tomatoes"), "0.5", RefillMode.UP_TO, "2");
        rule(user, catalog.get("Butter"), "0", RefillMode.UP_TO, "1");

        recipe(user, "Shopska salad", "Chop the vegetables and grate the cheese on top.",
                Map.of(catalog.get("Tomatoes"), "0.5", catalog.get("Cucumbers"), "0.3", catalog.get("White cheese"), "0.15"));
        recipe(user, "Pancakes", "Whisk the eggs with the milk, add the flour and cook thin pancakes.",
                Map.of(catalog.get("Fresh milk"), "0.5", catalog.get("Eggs"), "2", catalog.get("Flour"), "0.25"));
        recipe(user, "Spaghetti with tomato sauce", "Boil the spaghetti. Heat the purée and mix.",
                Map.of(catalog.get("Spaghetti"), "0.25", catalog.get("Tomato purée"), "0.25"));

        payments.topUp(user, new BigDecimal("150"), "sample");
    }

    private void put(AuthUser user, Product product, String quantity, String brand, int expiresInDays) {
        fridge.store(user.householdId(), product, new BigDecimal(quantity), brand,
                LocalDate.now(clock).plusDays(expiresInDays), EventType.ADDED, user.name(), "Sample data");
    }

    private void rule(AuthUser user, Product product, String min, RefillMode mode, String amount) {
        StockRule rule = new StockRule();
        rule.setHouseholdId(user.householdId());
        rule.setProduct(product);
        rule.setMinQuantity(new BigDecimal(min));
        rule.setRefillMode(mode);
        rule.setRefillAmount(new BigDecimal(amount));
        rules.save(rule);
    }

    private void recipe(AuthUser user, String name, String instructions, Map<Product, String> ingredients) {
        Recipe recipe = new Recipe();
        recipe.setHouseholdId(user.householdId());
        recipe.setName(name);
        recipe.setInstructions(instructions);
        ingredients.forEach((product, quantity) -> {
            RecipeIngredient ingredient = new RecipeIngredient();
            ingredient.setProduct(product);
            ingredient.setQuantity(new BigDecimal(quantity));
            recipe.addIngredient(ingredient);
        });
        recipes.save(recipe);
    }
}
