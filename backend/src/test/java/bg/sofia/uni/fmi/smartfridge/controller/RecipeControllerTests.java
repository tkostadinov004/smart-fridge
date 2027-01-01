package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.CreatePlanDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.IngredientDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.SaveRecipeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.PlanDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.recipe.RecipeDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.MissingIngredientsException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.PlanNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.recipe.RecipeNotFoundException;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.RecipeService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {RecipeController.class})
public class RecipeControllerTests extends BaseControllerTests {
    private static final UUID RECIPE_ID = uuid(5);
    private static final UUID PLAN_ID = uuid(9);
    private static final SaveRecipeDTO SAVE_RECIPE_DTO = new SaveRecipeDTO("Pancakes", "Mix and cook.",
            List.of(new IngredientDTO(MILK_ID, new BigDecimal("0.5"))));
    private static final CreatePlanDTO CREATE_PLAN_DTO = new CreatePlanDTO(RECIPE_ID, null, null, TODAY.plusDays(1));

    @MockitoBean
    private RecipeService recipeService;

    @MockitoBean
    private OrderFlowService orderFlowService;

    @Test
    public void testGetAllRecipes_ReturnsOk() throws Exception {
        when(recipeService.list(HOUSEHOLD_ID))
                .thenReturn(List.of(new RecipeDetailsDTO(RECIPE_ID, "Pancakes", "Mix and cook.", List.of(), true)));

        mockMvc.perform(asMember(get("/api/recipes")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(RECIPE_ID.toString()))
                .andExpect(jsonPath("$[0].name").value("Pancakes"))
                .andExpect(jsonPath("$[0].ready").value(true));
    }

    @Test
    public void testGetAllRecipes_ReturnsUnauthorizedWithoutToken() throws Exception {
        unauthorizedRequest(get("/api/recipes"));
    }

    @Test
    public void testCreateRecipe_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asMember(post("/api/recipes"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(SAVE_RECIPE_DTO)))
                .andExpect(status().isNoContent());

        verify(recipeService).save(MEMBER, null, SAVE_RECIPE_DTO);
    }

    @Test
    public void testCreateRecipe_ReturnsBadRequestWithoutIngredients() throws Exception {
        SaveRecipeDTO invalid = new SaveRecipeDTO("", null, List.of());

        mockMvc.perform(asOwner(post("/api/recipes"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").value(ValidationConstants.Recipe.BLANK_NAME))
                .andExpect(jsonPath("$.fields.ingredients").value(ValidationConstants.Recipe.NO_INGREDIENTS));
        verify(recipeService, never()).save(any(), any(), any());
    }

    @Test
    public void testCreateRecipe_ReturnsBadRequestOnInvalidIngredient() throws Exception {
        SaveRecipeDTO invalid = new SaveRecipeDTO("Pancakes", null, List.of(new IngredientDTO(null, BigDecimal.ZERO)));

        mockMvc.perform(asOwner(post("/api/recipes"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['ingredients[0].productId']")
                        .value(ValidationConstants.Recipe.NULL_INGREDIENT_PRODUCT))
                .andExpect(jsonPath("$.fields['ingredients[0].quantity']").value(ValidationConstants.QUANTITY_RANGE));
    }

    @Test
    public void testUpdateRecipe_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(put("/api/recipes/%s".formatted(RECIPE_ID)))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(SAVE_RECIPE_DTO)))
                .andExpect(status().isNoContent());

        verify(recipeService).save(OWNER, RECIPE_ID, SAVE_RECIPE_DTO);
    }

    @Test
    public void testUpdateRecipe_ReturnsNotFoundWhenMissing() throws Exception {
        doThrow(new RecipeNotFoundException(ExceptionMessages.Recipe.recipeNotFound()))
                .when(recipeService).save(OWNER, RECIPE_ID, SAVE_RECIPE_DTO);

        mockMvc.perform(asOwner(put("/api/recipes/%s".formatted(RECIPE_ID)))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(SAVE_RECIPE_DTO)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Recipe.recipeNotFound()));
    }

    @Test
    public void testDeleteRecipe_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(delete("/api/recipes/%s".formatted(RECIPE_ID))))
                .andExpect(status().isNoContent());

        verify(recipeService).delete(OWNER, RECIPE_ID);
    }

    @Test
    public void testDeleteRecipe_ReturnsNotFoundWhenMissing() throws Exception {
        doThrow(new RecipeNotFoundException(ExceptionMessages.Recipe.recipeNotFound()))
                .when(recipeService).delete(OWNER, RECIPE_ID);

        mockMvc.perform(asOwner(delete("/api/recipes/%s".formatted(RECIPE_ID))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Recipe.recipeNotFound()));
    }

    @Test
    public void testCookRecipe_ReturnsNewOrderIds() throws Exception {
        when(orderFlowService.checkStock(HOUSEHOLD_ID)).thenReturn(List.of(ORDER_ID));

        mockMvc.perform(asMember(post("/api/recipes/%s/cook".formatted(RECIPE_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newOrderIds[0]").value(ORDER_ID.toString()));

        verify(recipeService).cook(MEMBER, RECIPE_ID);
    }

    @Test
    public void testCookRecipe_ReturnsConflictWhenIngredientsAreMissing() throws Exception {
        String message = ExceptionMessages.Recipe.missingIngredients("Pancakes", "Milk");
        doThrow(new MissingIngredientsException(message)).when(recipeService).cook(OWNER, RECIPE_ID);

        mockMvc.perform(asOwner(post("/api/recipes/%s/cook".formatted(RECIPE_ID))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(message));
        verify(orderFlowService, never()).checkStock(any());
    }

    @Test
    public void testAddMissingToList_ReturnsNoContent() throws Exception {
        mockMvc.perform(asOwner(post("/api/recipes/%s/missing".formatted(RECIPE_ID))))
                .andExpect(status().isNoContent());

        verify(recipeService).addMissingToList(OWNER, RECIPE_ID);
    }

    @Test
    public void testGetPlans_ReturnsOk() throws Exception {
        PlanDetailsDTO plan = new PlanDetailsDTO(PLAN_ID, RECIPE_ID, null, "Pancakes", null, null, TODAY, "Owner");
        when(recipeService.plans(HOUSEHOLD_ID)).thenReturn(List.of(plan));

        mockMvc.perform(asOwner(get("/api/plans")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(PLAN_ID.toString()))
                .andExpect(jsonPath("$[0].title").value("Pancakes"))
                .andExpect(jsonPath("$[0].plannedFor").value(TODAY.toString()));
    }

    @Test
    public void testCreatePlan_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(post("/api/plans"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(CREATE_PLAN_DTO)))
                .andExpect(status().isNoContent());

        verify(recipeService).plan(OWNER, CREATE_PLAN_DTO);
    }

    @Test
    public void testCreatePlan_ReturnsBadRequestWithoutDate() throws Exception {
        CreatePlanDTO invalid = new CreatePlanDTO(RECIPE_ID, null, null, null);

        mockMvc.perform(asOwner(post("/api/plans"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.plannedFor").value(ValidationConstants.Recipe.NULL_PLAN_DATE));
        verify(recipeService, never()).plan(any(), any());
    }

    @Test
    public void testCompletePlan_ReturnsNewOrderIds() throws Exception {
        when(orderFlowService.checkStock(HOUSEHOLD_ID)).thenReturn(List.of());

        mockMvc.perform(asOwner(post("/api/plans/%s/done".formatted(PLAN_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newOrderIds").isEmpty());

        verify(recipeService).completePlan(OWNER, PLAN_ID);
    }

    @Test
    public void testCompletePlan_ReturnsNotFoundWhenMissing() throws Exception {
        doThrow(new PlanNotFoundException(ExceptionMessages.Recipe.planNotFound()))
                .when(recipeService).completePlan(OWNER, PLAN_ID);

        mockMvc.perform(asOwner(post("/api/plans/%s/done".formatted(PLAN_ID))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Recipe.planNotFound()));
    }

    @Test
    public void testCancelPlan_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(delete("/api/plans/%s".formatted(PLAN_ID))))
                .andExpect(status().isNoContent());

        verify(recipeService).cancelPlan(OWNER, PLAN_ID);
    }
}
