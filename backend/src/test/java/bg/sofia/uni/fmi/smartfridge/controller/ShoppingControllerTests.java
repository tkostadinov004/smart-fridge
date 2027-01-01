package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.shopping.AddToShoppingListDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.shopping.OrderNowDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.ShoppingListDTO;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.NothingToOrderException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.ShoppingItemAlreadyOrderedException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.ShoppingItemNotFoundException;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ShoppingService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ShoppingController.class})
public class ShoppingControllerTests extends BaseControllerTests {
    private static final UUID ITEM_ID = uuid(3);
    private static final BigDecimal QUANTITY = new BigDecimal("2");
    private static final AddToShoppingListDTO ADD_DTO = new AddToShoppingListDTO(MILK_ID, QUANTITY, "Low fat");

    @MockitoBean
    private ShoppingService shoppingService;

    @MockitoBean
    private ReplenishmentService replenishmentService;

    @Test
    public void testGetShoppingList_ReturnsOk() throws Exception {
        when(shoppingService.get(MEMBER)).thenReturn(new ShoppingListDTO(List.of(), List.of(), List.of(), null));

        mockMvc.perform(asMember(get("/api/shopping")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.low").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.quotes").isEmpty());
    }

    @Test
    public void testGetShoppingList_ReturnsUnauthorizedWithoutToken() throws Exception {
        unauthorizedRequest(get("/api/shopping"));
    }

    @Test
    public void testAddToShoppingList_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asMember(post("/api/shopping"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(ADD_DTO)))
                .andExpect(status().isNoContent());

        verify(shoppingService).add(MEMBER, MILK_ID, QUANTITY, "Low fat");
    }

    @Test
    public void testAddToShoppingList_ReturnsBadRequestOnInvalidData() throws Exception {
        AddToShoppingListDTO invalid = new AddToShoppingListDTO(null, new BigDecimal("1001"), null);

        mockMvc.perform(asMember(post("/api/shopping"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.productId").value(ValidationConstants.NULL_PRODUCT))
                .andExpect(jsonPath("$.fields.quantity").value(ValidationConstants.QUANTITY_RANGE));
        verify(shoppingService, never()).add(any(), any(), any(), any());
    }

    @Test
    public void testAddToShoppingList_ReturnsConflictWhenAlreadyOrdered() throws Exception {
        doThrow(new ShoppingItemAlreadyOrderedException(ExceptionMessages.Shopping.alreadyOrdered(ORDER_ID)))
                .when(shoppingService).add(any(), any(), any(), any());

        mockMvc.perform(asMember(post("/api/shopping"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(ADD_DTO)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Shopping.alreadyOrdered(ORDER_ID)));
    }

    @Test
    public void testAcceptItem_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(post("/api/shopping/%s/accept".formatted(ITEM_ID))))
                .andExpect(status().isNoContent());

        verify(shoppingService).accept(OWNER, ITEM_ID);
    }

    @Test
    public void testAcceptItem_ReturnsForbiddenWhenNotOwner() throws Exception {
        doThrow(new NotHouseholdOwnerException(ExceptionMessages.Auth.ownerOnly()))
                .when(shoppingService).accept(MEMBER, ITEM_ID);

        mockMvc.perform(asMember(post("/api/shopping/%s/accept".formatted(ITEM_ID))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Auth.ownerOnly()));
    }

    @Test
    public void testRemoveItem_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(delete("/api/shopping/%s".formatted(ITEM_ID))))
                .andExpect(status().isNoContent());

        verify(shoppingService).remove(OWNER, ITEM_ID);
    }

    @Test
    public void testRemoveItem_ReturnsNotFoundWhenMissing() throws Exception {
        doThrow(new ShoppingItemNotFoundException(ExceptionMessages.Shopping.shoppingItemNotFound()))
                .when(shoppingService).remove(OWNER, ITEM_ID);

        mockMvc.perform(asOwner(delete("/api/shopping/%s".formatted(ITEM_ID))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Shopping.shoppingItemNotFound()));
    }

    @Test
    public void testOrderNow_ReturnsNewOrderIds() throws Exception {
        BigDecimal maxTotal = new BigDecimal("50");
        when(replenishmentService.orderNow(OWNER, maxTotal, uuid(2))).thenReturn(List.of(ORDER_ID));

        mockMvc.perform(asOwner(post("/api/shopping/order"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new OrderNowDTO(maxTotal, uuid(2)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newOrderIds[0]").value(ORDER_ID.toString()));
    }

    @Test
    public void testOrderNow_OrdersWithoutLimitWhenMaxTotalIsMissing() throws Exception {
        when(replenishmentService.orderNow(OWNER, null, null)).thenReturn(List.of(ORDER_ID));

        mockMvc.perform(asOwner(post("/api/shopping/order"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new OrderNowDTO(null, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newOrderIds[0]").value(ORDER_ID.toString()));
    }

    @Test
    public void testOrderNow_ReturnsBadRequestWhenMaxTotalIsTooLow() throws Exception {
        mockMvc.perform(asOwner(post("/api/shopping/order"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new OrderNowDTO(new BigDecimal("0.5"), null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.maxTotal").value(ValidationConstants.Shopping.MIN_ORDER_TOTAL));
        verify(replenishmentService, never()).orderNow(any(), any(), any());
    }

    @Test
    public void testOrderNow_ReturnsConflictWhenListIsEmpty() throws Exception {
        when(replenishmentService.orderNow(OWNER, null, null))
                .thenThrow(new NothingToOrderException(ExceptionMessages.Shopping.emptyList()));

        mockMvc.perform(asOwner(post("/api/shopping/order"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new OrderNowDTO(null, null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Shopping.emptyList()));
    }

    @Test
    public void testOrderNow_ReturnsForbiddenWhenNotOwner() throws Exception {
        when(replenishmentService.orderNow(MEMBER, null, null))
                .thenThrow(new NotHouseholdOwnerException(ExceptionMessages.Auth.ownerOnly()));

        mockMvc.perform(asMember(post("/api/shopping/order"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new OrderNowDTO(null, null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Auth.ownerOnly()));
    }
}
