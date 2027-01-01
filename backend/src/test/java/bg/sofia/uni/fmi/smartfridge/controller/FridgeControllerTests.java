package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.fridge.AddToFridgeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.fridge.ConsumeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.fridge.CorrectBatchDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeEventDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.StockDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.fridge.BatchNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.fridge.InsufficientFridgeStockException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeViewService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {FridgeController.class})
public class FridgeControllerTests extends BaseControllerTests {
    private static final UUID BATCH_ID = uuid(7);
    private static final BigDecimal QUANTITY = new BigDecimal("0.5");
    private static final AddToFridgeDTO ADD_DTO = new AddToFridgeDTO(MILK_ID, QUANTITY, "Meadow", TODAY.plusDays(5));
    private static final ConsumeDTO CONSUME_DTO = new ConsumeDTO(MILK_ID, QUANTITY, false, null);
    private static final CorrectBatchDTO CORRECT_DTO = new CorrectBatchDTO(QUANTITY, TODAY.plusDays(3));

    @MockitoBean
    private FridgeService fridgeService;

    @MockitoBean
    private FridgeViewService fridgeViewService;

    @MockitoBean
    private OrderFlowService orderFlowService;

    @Test
    public void testGetStock_ReturnsOk() throws Exception {
        StockDetailsDTO milk = new StockDetailsDTO(MILK_ID, "Milk", Category.DAIRY, "l", null, QUANTITY,
                new BigDecimal("3"), BigDecimal.ZERO, true, TODAY, null, null, List.of());
        when(fridgeViewService.stock(HOUSEHOLD_ID)).thenReturn(List.of(milk));

        mockMvc.perform(asMember(get("/api/fridge")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value(MILK_ID.toString()))
                .andExpect(jsonPath("$[0].name").value("Milk"))
                .andExpect(jsonPath("$[0].low").value(true))
                .andExpect(jsonPath("$[0].nearestExpiry").value(TODAY.toString()));
    }

    @Test
    public void testGetStock_ReturnsUnauthorizedWithoutToken() throws Exception {
        unauthorizedRequest(get("/api/fridge"));
    }

    @Test
    public void testGetStock_ReturnsUnauthorizedWithInvalidToken() throws Exception {
        unauthorizedRequest(get("/api/fridge").header(HttpHeaders.AUTHORIZATION, "Bearer invalid"));
    }

    @Test
    public void testGetEvents_ReturnsOk() throws Exception {
        FridgeEventDTO event = new FridgeEventDTO(uuid(1), "Milk", "l", EventType.CONSUMED, QUANTITY, "Owner", null, NOW);
        when(fridgeViewService.events(HOUSEHOLD_ID)).thenReturn(List.of(event));

        mockMvc.perform(asOwner(get("/api/fridge/events")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].product").value("Milk"))
                .andExpect(jsonPath("$[0].type").value(EventType.CONSUMED.name()));
    }

    @Test
    public void testAdd_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asMember(post("/api/fridge/add"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(ADD_DTO)))
                .andExpect(status().isNoContent());

        verify(fridgeService).add(MEMBER, MILK_ID, QUANTITY, "Meadow", TODAY.plusDays(5));
    }

    @Test
    public void testAdd_ReturnsBadRequestOnInvalidData() throws Exception {
        AddToFridgeDTO invalid = new AddToFridgeDTO(null, BigDecimal.ZERO, null, null);

        mockMvc.perform(asOwner(post("/api/fridge/add"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.productId").value(ValidationConstants.NULL_PRODUCT))
                .andExpect(jsonPath("$.fields.quantity").value(ValidationConstants.QUANTITY_RANGE));
        verify(fridgeService, never()).add(any(), any(), any(), any(), any());
    }

    @Test
    public void testAdd_ReturnsNotFoundWhenProductIsMissing() throws Exception {
        doThrow(new ProductNotFoundException(ExceptionMessages.Product.productNotFound()))
                .when(fridgeService).add(any(), any(), any(), any(), any());

        mockMvc.perform(asOwner(post("/api/fridge/add"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(ADD_DTO)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Product.productNotFound()));
    }

    @Test
    public void testConsume_ReturnsNewOrderIds() throws Exception {
        when(orderFlowService.checkStock(HOUSEHOLD_ID)).thenReturn(List.of(ORDER_ID));

        mockMvc.perform(asOwner(post("/api/fridge/consume"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(CONSUME_DTO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newOrderIds[0]").value(ORDER_ID.toString()));

        verify(fridgeService).consume(OWNER, MILK_ID, QUANTITY, false, null);
    }

    @Test
    public void testConsume_ReturnsConflictWhenNotEnoughInFridge() throws Exception {
        String message = ExceptionMessages.Fridge.notEnough("0,2 l", "Milk");
        doThrow(new InsufficientFridgeStockException(message))
                .when(fridgeService).consume(any(), any(), any(), anyBoolean(), any());

        mockMvc.perform(asOwner(post("/api/fridge/consume"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(CONSUME_DTO)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(message));
        verify(orderFlowService, never()).checkStock(any());
    }

    @Test
    public void testCorrect_ReturnsNewOrderIds() throws Exception {
        when(orderFlowService.checkStock(HOUSEHOLD_ID)).thenReturn(List.of());

        mockMvc.perform(asOwner(put("/api/fridge/items/%s".formatted(BATCH_ID)))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(CORRECT_DTO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newOrderIds").isEmpty());

        verify(fridgeService).correct(OWNER, BATCH_ID, QUANTITY, TODAY.plusDays(3));
    }

    @Test
    public void testCorrect_ReturnsBadRequestOnInvalidData() throws Exception {
        CorrectBatchDTO invalid = new CorrectBatchDTO(new BigDecimal("-1"), null);

        mockMvc.perform(asOwner(put("/api/fridge/items/%s".formatted(BATCH_ID)))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.quantity").value(ValidationConstants.QUANTITY_RANGE));
    }

    @Test
    public void testCorrect_ReturnsNotFoundWhenBatchIsMissing() throws Exception {
        doThrow(new BatchNotFoundException(ExceptionMessages.Fridge.batchNotFound()))
                .when(fridgeService).correct(any(), any(), any(), any());

        mockMvc.perform(asOwner(put("/api/fridge/items/%s".formatted(BATCH_ID)))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(CORRECT_DTO)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Fridge.batchNotFound()));
    }
}
