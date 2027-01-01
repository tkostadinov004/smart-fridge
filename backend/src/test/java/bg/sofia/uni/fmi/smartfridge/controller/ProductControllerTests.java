package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.product.CreateProductDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.product.ProductDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductAlreadyExistsException;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.service.contract.ProductService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static bg.sofia.uni.fmi.smartfridge.TestData.BUTTER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.butter;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ProductController.class})
public class ProductControllerTests extends BaseControllerTests {
    private static final CreateProductDTO CREATE_PRODUCT_DTO =
            new CreateProductDTO("Milk", Category.DAIRY, "l", 7, null);

    @MockitoBean
    private ProductService productService;

    @Test
    public void testGetAllProducts_ReturnsOk() throws Exception {
        when(productService.list(HOUSEHOLD_ID)).thenReturn(List.of(
                ProductDetailsDTO.from(milk(), List.of("Meadow")), ProductDetailsDTO.from(butter(), List.of())));

        mockMvc.perform(asOwner(get("/api/products")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(MILK_ID.toString()))
                .andExpect(jsonPath("$[0].brands[0]").value("Meadow"))
                .andExpect(jsonPath("$[1].id").value(BUTTER_ID.toString()))
                .andExpect(jsonPath("$[1].unit").value("kg"));
    }

    @Test
    public void testGetAllProducts_ReturnsUnauthorizedWithoutToken() throws Exception {
        unauthorizedRequest(get("/api/products"));
    }

    @Test
    public void testCreateProduct_ReturnsCreatedProduct() throws Exception {
        when(productService.create(MEMBER, CREATE_PRODUCT_DTO)).thenReturn(ProductDetailsDTO.from(milk(), List.of()));

        mockMvc.perform(asMember(post("/api/products"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(CREATE_PRODUCT_DTO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(MILK_ID.toString()))
                .andExpect(jsonPath("$.name").value("Milk"))
                .andExpect(jsonPath("$.category").value(Category.DAIRY.name()));
    }

    @Test
    public void testCreateProduct_ReturnsBadRequestOnInvalidData() throws Exception {
        CreateProductDTO invalid = new CreateProductDTO("", null, "g", 0, null);

        mockMvc.perform(asOwner(post("/api/products"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").value(ValidationConstants.Product.BLANK_NAME))
                .andExpect(jsonPath("$.fields.category").value(ValidationConstants.Product.NULL_CATEGORY))
                .andExpect(jsonPath("$.fields.unit").value(ValidationConstants.Product.INVALID_UNIT))
                .andExpect(jsonPath("$.fields.shelfLifeDays").exists());
        verify(productService, never()).create(any(), any());
    }

    @Test
    public void testCreateProduct_ReturnsConflictWhenProductAlreadyExists() throws Exception {
        when(productService.create(any(), any()))
                .thenThrow(new ProductAlreadyExistsException(ExceptionMessages.Product.productAlreadyExists("Milk")));

        mockMvc.perform(asOwner(post("/api/products"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(CREATE_PRODUCT_DTO)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Product.productAlreadyExists("Milk")));
    }
}
