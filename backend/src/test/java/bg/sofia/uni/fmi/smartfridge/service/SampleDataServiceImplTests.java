package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.model.recipe.Recipe;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.repository.RecipeRepository;
import bg.sofia.uni.fmi.smartfridge.repository.StockRuleRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PaymentService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.product;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class SampleDataServiceImplTests {
    private static final List<String> NAMES = List.of("Fresh milk", "Yogurt", "White cheese", "Butter", "Eggs",
            "Chicken fillet", "Tomatoes", "Cucumbers", "Bread", "Orange juice", "Spaghetti", "Tomato purée", "Flour");

    @Mock
    private ProductRepository products;
    @Mock
    private StockRuleRepository rules;
    @Mock
    private RecipeRepository recipes;
    @Mock
    private FridgeService fridge;
    @Mock
    private PaymentService payments;

    private SampleDataServiceImpl service;

    private Map<String, Product> catalog;

    @BeforeEach
    void setUp() {
        service = new SampleDataServiceImpl(products, rules, recipes, fridge, payments, CLOCK);
        catalog = IntStream.range(0, NAMES.size())
                .mapToObj(i -> product(uuid(i + 1), NAMES.get(i), Category.DAIRY, "kg", 7))
                .collect(Collectors.toMap(Product::getName, Function.identity()));
        when(products.findVisible(HOUSEHOLD_ID)).thenReturn(List.copyOf(catalog.values()));
    }

    @Test
    void testFill_StoresSampleBatches() {
        service.fill(OWNER);

        verify(fridge, times(12)).store(eq(HOUSEHOLD_ID), any(Product.class), any(BigDecimal.class), any(),
                any(), eq(EventType.ADDED), eq(OWNER.name()), eq("Sample data"));
        verify(fridge, times(1)).store(HOUSEHOLD_ID, catalog.get("Fresh milk"), new BigDecimal("2"), "White Meadow",
                TODAY.plusDays(5), EventType.ADDED, OWNER.name(), "Sample data");
    }

    @Test
    void testFill_SavesStockRules() {
        service.fill(OWNER);

        ArgumentCaptor<StockRule> captor = ArgumentCaptor.forClass(StockRule.class);
        verify(rules, times(5)).save(captor.capture());
        assertThat(captor.getAllValues()).allSatisfy(rule -> assertEquals(HOUSEHOLD_ID, rule.getHouseholdId()));
        StockRule eggs = captor.getAllValues().get(1);
        assertEquals(catalog.get("Eggs"), eggs.getProduct());
        assertEquals(RefillMode.FIXED, eggs.getRefillMode());
        assertThat(eggs.getMinQuantity()).isEqualByComparingTo("4");
        assertThat(eggs.getRefillAmount()).isEqualByComparingTo("10");
    }

    @Test
    void testFill_SavesRecipes() {
        service.fill(OWNER);

        ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
        verify(recipes, times(3)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(Recipe::getName)
                .containsExactly("Shopska salad", "Pancakes", "Spaghetti with tomato sauce");
        assertThat(captor.getAllValues()).extracting(recipe -> recipe.getIngredients().size())
                .containsExactly(3, 3, 2);
    }

    @Test
    void testFill_TopsUpTheWallet() {
        service.fill(OWNER);

        verify(payments, times(1)).topUp(OWNER, new BigDecimal("150"), "sample");
    }
}
