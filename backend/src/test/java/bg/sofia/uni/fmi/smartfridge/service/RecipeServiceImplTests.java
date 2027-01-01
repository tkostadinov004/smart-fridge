package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.CreatePlanDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.IngredientDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.SaveRecipeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.RecipeDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.MissingIngredientsException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.PlanNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.RecipeNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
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
import bg.sofia.uni.fmi.smartfridge.service.contract.ShoppingService;
import bg.sofia.uni.fmi.smartfridge.service.contract.StockService;
import bg.sofia.uni.fmi.smartfridge.service.engine.StockLevel;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.product;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static bg.sofia.uni.fmi.smartfridge.TestData.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class RecipeServiceImplTests {
    private static final UUID RECIPE_ID = uuid(3);
    private static final UUID PLAN_ID = uuid(4);
    private static final UUID EGGS_ID = uuid(5);

    @Mock
    private HouseholdGuard guard;
    @Mock
    private RecipeRepository recipes;
    @Mock
    private PlannedUseRepository plans;
    @Mock
    private ProductRepository products;
    @Mock
    private StockService stock;
    @Mock
    private FridgeService fridge;
    @Mock
    private ShoppingService shopping;

    private RecipeServiceImpl service;

    private Product milk;
    private Product eggs;
    private Recipe pancakes;

    @BeforeEach
    void setUp() {
        service = new RecipeServiceImpl(guard, recipes, plans, products, stock, fridge, shopping, CLOCK);
        milk = milk();
        eggs = product(EGGS_ID, "Eggs", Category.EGGS, "pcs", 20);
        pancakes = recipe("Pancakes", ingredient(milk, "1"), ingredient(eggs, "2"));
    }

    @Test
    void testList_MarksRecipesThatCanBeCooked() {
        Recipe milkshake = recipe("Milkshake", ingredient(milk, "2"));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(level(milk, "2")));
        when(recipes.findByHouseholdIdOrderByName(HOUSEHOLD_ID)).thenReturn(List.of(milkshake, pancakes));

        List<RecipeDetailsDTO> result = service.list(HOUSEHOLD_ID);

        assertTrue(result.get(0).ready());
        assertFalse(result.get(1).ready());
        assertThat(result.get(1).ingredients().get(0).available()).isEqualByComparingTo("2");
        assertThat(result.get(1).ingredients().get(1).available()).isEqualByComparingTo("0");
    }

    @Test
    void testSave_ThrowsOnUnknownRecipe() {
        when(recipes.findByIdAndHouseholdId(RECIPE_ID, HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.save(OWNER, RECIPE_ID, new SaveRecipeDTO("Pancakes", null, List.of())))
                .hasMessage(ExceptionMessages.Recipe.recipeNotFound())
                .isExactlyInstanceOf(RecipeNotFoundException.class);
    }

    @Test
    void testSave_ThrowsOnInvisibleIngredient() {
        SaveRecipeDTO dto = new SaveRecipeDTO("Pancakes", null, List.of(new IngredientDTO(MILK_ID, BigDecimal.ONE)));
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.save(OWNER, null, dto))
                .hasMessage(ExceptionMessages.Product.productNotFound())
                .isExactlyInstanceOf(ProductNotFoundException.class);

        verify(recipes, never()).save(any());
    }

    @Test
    void testSave_ThrowsOnDuplicateIngredient() {
        SaveRecipeDTO dto = new SaveRecipeDTO("Pancakes", null, List.of(
                new IngredientDTO(MILK_ID, BigDecimal.ONE), new IngredientDTO(MILK_ID, BigDecimal.TEN)));
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(milk));

        assertThatThrownBy(() -> service.save(OWNER, null, dto))
                .hasMessage(ExceptionMessages.Recipe.duplicateIngredient("Milk"))
                .isExactlyInstanceOf(InvalidRequestException.class);

        verify(recipes, never()).save(any());
    }

    @Test
    void testSave_CreatesRecipe() {
        SaveRecipeDTO dto = new SaveRecipeDTO(" Pancakes ", "Mix and fry.", List.of(
                new IngredientDTO(MILK_ID, BigDecimal.ONE), new IngredientDTO(EGGS_ID, new BigDecimal("2"))));
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(milk));
        when(products.findVisibleById(HOUSEHOLD_ID, EGGS_ID)).thenReturn(Optional.of(eggs));

        service.save(OWNER, null, dto);

        ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
        verify(recipes, times(1)).save(captor.capture());
        Recipe saved = captor.getValue();
        assertEquals(HOUSEHOLD_ID, saved.getHouseholdId());
        assertEquals("Pancakes", saved.getName());
        assertEquals("Mix and fry.", saved.getInstructions());
        assertEquals(2, saved.getIngredients().size());
        assertSame(eggs, saved.getIngredients().get(1).getProduct());
        assertSame(saved, saved.getIngredients().get(1).getRecipe());
    }

    @Test
    void testSave_ReplacesIngredientsOfExistingRecipe() {
        foundRecipe();
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(milk));

        service.save(OWNER, RECIPE_ID, new SaveRecipeDTO("Pancakes", null, List.of(new IngredientDTO(MILK_ID, BigDecimal.TEN))));

        assertEquals(1, pancakes.getIngredients().size());
        assertThat(pancakes.getIngredients().get(0).getQuantity()).isEqualByComparingTo("10");
        verify(recipes, times(1)).save(pancakes);
    }

    @Test
    void testDelete_DeletesRecipe() {
        foundRecipe();

        service.delete(OWNER, RECIPE_ID);

        verify(guard, times(1)).lock(HOUSEHOLD_ID);
        verify(recipes, times(1)).delete(pancakes);
    }

    @Test
    void testCook_ThrowsOnMissingIngredients() {
        foundRecipe();
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(level(milk, "2"), level(eggs, "1")));

        assertThatThrownBy(() -> service.cook(OWNER, RECIPE_ID))
                .hasMessage(ExceptionMessages.Recipe.missingIngredients("Pancakes", "Eggs"))
                .isExactlyInstanceOf(MissingIngredientsException.class);

        verifyNoInteractions(fridge);
    }

    @Test
    void testCook_TakesIngredientsFromFridge() {
        foundRecipe();
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(level(milk, "2"), level(eggs, "6")));

        service.cook(OWNER, RECIPE_ID);

        verify(fridge, times(1)).take(eq(OWNER), eq(MILK_ID), argThat(q -> q.compareTo(BigDecimal.ONE) == 0),
                eq(EventType.CONSUMED), eq("Recipe: Pancakes"));
        verify(fridge, times(1)).take(eq(OWNER), eq(EGGS_ID), argThat(q -> q.compareTo(new BigDecimal("2")) == 0),
                eq(EventType.CONSUMED), eq("Recipe: Pancakes"));
    }

    @Test
    void testAddMissingToList_AddsOnlyWhatIsMissing() {
        Recipe omelette = recipe("Omelette", ingredient(milk, "3"), ingredient(eggs, "2"));
        when(recipes.findByIdAndHouseholdId(RECIPE_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(omelette));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(level(milk, "2"), level(eggs, "6")));

        service.addMissingToList(OWNER, RECIPE_ID);

        verify(shopping, times(1)).put(eq(OWNER), eq(milk), argThat(q -> q.compareTo(BigDecimal.ONE) == 0),
                eq("for Omelette"));
        verify(shopping, never()).put(any(), eq(eggs), any(), anyString());
    }

    @Test
    void testPlan_ThrowsOnDateInThePast() {
        CreatePlanDTO dto = new CreatePlanDTO(RECIPE_ID, null, null, TODAY.minusDays(1));

        assertThatThrownBy(() -> service.plan(OWNER, dto))
                .hasMessage(ExceptionMessages.dateInThePast())
                .isExactlyInstanceOf(InvalidRequestException.class);
    }

    @Test
    void testPlan_ThrowsWithoutRecipeOrProductQuantity() {
        CreatePlanDTO dto = new CreatePlanDTO(null, MILK_ID, null, TODAY);

        assertThatThrownBy(() -> service.plan(OWNER, dto))
                .hasMessage(ExceptionMessages.Recipe.noPlanTarget())
                .isExactlyInstanceOf(InvalidRequestException.class);

        verify(plans, never()).save(any());
    }

    @Test
    void testPlan_PlansRecipe() {
        foundRecipe();

        service.plan(OWNER, new CreatePlanDTO(RECIPE_ID, null, null, TODAY));

        PlannedUse saved = savedPlan();
        assertSame(pancakes, saved.getRecipe());
        assertNull(saved.getProduct());
        assertEquals(TODAY, saved.getPlannedFor());
        assertEquals(PlanStatus.PLANNED, saved.getStatus());
        assertEquals(OWNER.name(), saved.getCreatedBy());
    }

    @Test
    void testPlan_PlansProductQuantity() {
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(milk));

        service.plan(OWNER, new CreatePlanDTO(null, MILK_ID, new BigDecimal("0.5"), TODAY.plusDays(1)));

        PlannedUse saved = savedPlan();
        assertNull(saved.getRecipe());
        assertSame(milk, saved.getProduct());
        assertThat(saved.getQuantity()).isEqualByComparingTo("0.5");
    }

    @Test
    void testCompletePlan_ThrowsOnUnknownPlan() {
        when(plans.findByIdAndHouseholdId(PLAN_ID, HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.completePlan(OWNER, PLAN_ID))
                .hasMessage(ExceptionMessages.Recipe.planNotFound())
                .isExactlyInstanceOf(PlanNotFoundException.class);
    }

    @Test
    void testCompletePlan_IgnoresPlanThatIsNotPlanned() {
        PlannedUse plan = plan(PlanStatus.CANCELLED);
        plan.setProduct(milk);
        when(plans.findByIdAndHouseholdId(PLAN_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(plan));

        service.completePlan(OWNER, PLAN_ID);

        assertEquals(PlanStatus.CANCELLED, plan.getStatus());
        verifyNoInteractions(fridge);
    }

    @Test
    void testCompletePlan_TakesPlannedProduct() {
        PlannedUse plan = plan(PlanStatus.PLANNED);
        plan.setProduct(milk);
        plan.setQuantity(new BigDecimal("0.5"));
        when(plans.findByIdAndHouseholdId(PLAN_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(plan));

        service.completePlan(OWNER, PLAN_ID);

        verify(fridge, times(1)).take(OWNER, MILK_ID, plan.getQuantity(), EventType.CONSUMED, "As planned");
        assertEquals(PlanStatus.DONE, plan.getStatus());
    }

    @Test
    void testCompletePlan_CooksPlannedRecipe() {
        PlannedUse plan = plan(PlanStatus.PLANNED);
        plan.setRecipe(pancakes);
        when(plans.findByIdAndHouseholdId(PLAN_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(plan));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(level(milk, "1"), level(eggs, "2")));

        service.completePlan(OWNER, PLAN_ID);

        verify(fridge, times(2)).take(eq(OWNER), any(), any(), eq(EventType.CONSUMED), eq("Recipe: Pancakes"));
        assertEquals(PlanStatus.DONE, plan.getStatus());
    }

    @Test
    void testCompletePlan_KeepsPlanWhenIngredientsAreMissing() {
        PlannedUse plan = plan(PlanStatus.PLANNED);
        plan.setRecipe(pancakes);
        when(plans.findByIdAndHouseholdId(PLAN_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(plan));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of());

        assertThatThrownBy(() -> service.completePlan(OWNER, PLAN_ID))
                .isExactlyInstanceOf(MissingIngredientsException.class);

        assertEquals(PlanStatus.PLANNED, plan.getStatus());
    }

    @Test
    void testCancelPlan_CancelsPlannedUse() {
        PlannedUse plan = plan(PlanStatus.PLANNED);
        when(plans.findByIdAndHouseholdId(PLAN_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(plan));

        service.cancelPlan(OWNER, PLAN_ID);

        assertEquals(PlanStatus.CANCELLED, plan.getStatus());
    }

    @Test
    void testCancelPlan_KeepsCompletedPlan() {
        PlannedUse plan = plan(PlanStatus.DONE);
        when(plans.findByIdAndHouseholdId(PLAN_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(plan));

        service.cancelPlan(OWNER, PLAN_ID);

        assertEquals(PlanStatus.DONE, plan.getStatus());
    }

    private void foundRecipe() {
        when(recipes.findByIdAndHouseholdId(RECIPE_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(pancakes));
    }

    private PlannedUse savedPlan() {
        ArgumentCaptor<PlannedUse> captor = ArgumentCaptor.forClass(PlannedUse.class);
        verify(plans, times(1)).save(captor.capture());
        assertEquals(HOUSEHOLD_ID, captor.getValue().getHouseholdId());
        return captor.getValue();
    }

    private static Recipe recipe(String name, RecipeIngredient... ingredients) {
        Recipe recipe = new Recipe();
        recipe.setHouseholdId(HOUSEHOLD_ID);
        recipe.setName(name);
        for (RecipeIngredient ingredient : ingredients) {
            recipe.addIngredient(ingredient);
        }
        return withId(recipe, RECIPE_ID);
    }

    private static RecipeIngredient ingredient(Product product, String quantity) {
        RecipeIngredient ingredient = new RecipeIngredient();
        ingredient.setProduct(product);
        ingredient.setQuantity(new BigDecimal(quantity));
        return ingredient;
    }

    private static PlannedUse plan(PlanStatus status) {
        PlannedUse plan = new PlannedUse();
        plan.setHouseholdId(HOUSEHOLD_ID);
        plan.setPlannedFor(TODAY);
        plan.setStatus(status);
        return withId(plan, PLAN_ID);
    }

    private static StockLevel level(Product product, String quantity) {
        return new StockLevel(product, null, List.of(), new BigDecimal(quantity), BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
