package bg.smartfridge.service;

import bg.smartfridge.domain.EventType;
import bg.smartfridge.domain.Product;
import bg.smartfridge.domain.Recipe;
import bg.smartfridge.domain.RecipeIngredient;
import bg.smartfridge.domain.RefillMode;
import bg.smartfridge.domain.StockRule;
import bg.smartfridge.repo.ProductRepository;
import bg.smartfridge.repo.RecipeRepository;
import bg.smartfridge.repo.StockRuleRepository;
import bg.smartfridge.security.AuthUser;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Примерно съдържание по желание при регистрация, за да има какво да се пробва веднага. */
@Service
@Transactional
public class SampleData {

    private final ProductRepository products;
    private final StockRuleRepository rules;
    private final RecipeRepository recipes;
    private final FridgeService fridge;
    private final PaymentService payments;
    private final Clock clock;

    public SampleData(ProductRepository products, StockRuleRepository rules, RecipeRepository recipes,
                      FridgeService fridge, PaymentService payments, Clock clock) {
        this.products = products;
        this.rules = rules;
        this.recipes = recipes;
        this.fridge = fridge;
        this.payments = payments;
        this.clock = clock;
    }

    public void fill(AuthUser user) {
        Map<String, Product> catalog = products.findVisible(user.householdId()).stream()
                .collect(Collectors.toMap(Product::getName, Function.identity()));

        put(user, catalog.get("Прясно мляко"), "2", "Бяла поляна", 5);
        put(user, catalog.get("Кисело мляко"), "4", "Горски дол", 12);
        put(user, catalog.get("Краве сирене"), "0.6", "Стара кошара", 20);
        put(user, catalog.get("Масло"), "1", "Бяла поляна", 40);
        put(user, catalog.get("Яйца"), "8", "Весела кокошка", 14);
        put(user, catalog.get("Пилешко филе"), "0.5", "Родопска ферма", 1);
        put(user, catalog.get("Домати"), "1.2", "Полето", 4);
        put(user, catalog.get("Краставици"), "0.8", "Полето", 5);
        put(user, catalog.get("Хляб"), "1", "Топла пещ", 2);
        put(user, catalog.get("Портокалов сок"), "1", "Сочен ден", 20);
        put(user, catalog.get("Спагети"), "0.5", "Мелница", 300);
        put(user, catalog.get("Доматено пюре"), "0.5", "Пловдивска градина", 200);

        rule(user, catalog.get("Прясно мляко"), "1", RefillMode.UP_TO, "3");
        rule(user, catalog.get("Яйца"), "4", RefillMode.FIXED, "10");
        rule(user, catalog.get("Кисело мляко"), "2", RefillMode.UP_TO, "6");
        rule(user, catalog.get("Домати"), "0.5", RefillMode.UP_TO, "2");
        rule(user, catalog.get("Масло"), "0", RefillMode.UP_TO, "1");

        recipe(user, "Шопска салата", "Нарежете зеленчуците, настържете сиренето отгоре.",
                Map.of(catalog.get("Домати"), "0.5", catalog.get("Краставици"), "0.3", catalog.get("Краве сирене"), "0.15"));
        recipe(user, "Палачинки", "Разбийте яйцата с млякото, добавете брашното и изпечете тънки палачинки.",
                Map.of(catalog.get("Прясно мляко"), "0.5", catalog.get("Яйца"), "2", catalog.get("Брашно"), "0.25"));
        recipe(user, "Спагети с доматен сос", "Сварете спагетите. Затоплете пюрето и смесете.",
                Map.of(catalog.get("Спагети"), "0.25", catalog.get("Доматено пюре"), "0.25"));

        payments.topUp(user, new BigDecimal("150"), "sample");
    }

    private void put(AuthUser user, Product product, String quantity, String brand, int expiresInDays) {
        fridge.store(user.householdId(), product, new BigDecimal(quantity), brand,
                LocalDate.now(clock).plusDays(expiresInDays), EventType.ADDED, user.name(), "Примерни данни");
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
