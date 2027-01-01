package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.input.product.CreateProductDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.product.ProductDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductAlreadyExistsException;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.repository.OfferRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static bg.sofia.uni.fmi.smartfridge.TestData.BUTTER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.butter;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.offer;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ProductServiceImplTests {
    @Mock
    private ProductRepository products;
    @Mock
    private OfferRepository offers;

    @InjectMocks
    private ProductServiceImpl service;

    @Test
    void testList_ReturnsSortedDistinctBrandsPerProduct() {
        Product milk = milk();
        Product butter = butter();
        Merchant shop = shop();
        when(products.findVisible(HOUSEHOLD_ID)).thenReturn(List.of(milk, butter));
        when(offers.findForProducts(List.of(MILK_ID, BUTTER_ID))).thenReturn(List.of(
                offer(uuid(1), shop, milk, "Zeta", "1", "2", 10),
                offer(uuid(2), shop, milk, "Alpha", "1", "2", 10),
                offer(uuid(3), shop, milk, "Alpha", "0.5", "1", 10)));

        List<ProductDetailsDTO> result = service.list(HOUSEHOLD_ID);

        assertEquals(2, result.size());
        assertEquals("Milk", result.get(0).name());
        assertEquals(List.of("Alpha", "Zeta"), result.get(0).brands());
        assertTrue(result.get(1).brands().isEmpty());
    }

    @Test
    void testCreate_ThrowsWhenNameIsTakenIgnoringCase() {
        CreateProductDTO dto = new CreateProductDTO(" milk ", Category.DAIRY, "l", 7, null);
        when(products.findVisible(HOUSEHOLD_ID)).thenReturn(List.of(milk()));

        assertThatThrownBy(() -> service.create(OWNER, dto))
                .hasMessage(ExceptionMessages.Product.productAlreadyExists("milk"))
                .isExactlyInstanceOf(ProductAlreadyExistsException.class);

        verify(products, never()).save(any());
    }

    @Test
    void testCreate_SavesHouseholdProduct() {
        CreateProductDTO dto = new CreateProductDTO(" Oat milk ", Category.DRINKS, "l", 10, " ");
        when(products.findVisible(HOUSEHOLD_ID)).thenReturn(List.of(milk()));

        ProductDetailsDTO result = service.create(OWNER, dto);

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(products, times(1)).save(captor.capture());
        assertEquals(HOUSEHOLD_ID, captor.getValue().getHouseholdId());
        assertEquals("Oat milk", captor.getValue().getName());
        assertEquals(Category.DRINKS, captor.getValue().getCategory());
        assertEquals("l", captor.getValue().getUnit());
        assertEquals(10, captor.getValue().getShelfLifeDays());
        assertNull(captor.getValue().getBarcode());

        assertEquals("Oat milk", result.name());
        assertTrue(result.brands().isEmpty());
    }

    @Test
    void testCreate_TrimsBarcode() {
        CreateProductDTO dto = new CreateProductDTO("Oat milk", Category.DRINKS, "l", 10, " 123 ");
        when(products.findVisible(HOUSEHOLD_ID)).thenReturn(List.of());

        assertEquals("123", service.create(OWNER, dto).barcode());
    }
}
