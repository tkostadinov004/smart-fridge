package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.dto.input.product.CreateProductDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.product.ProductDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductAlreadyExistsException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for the product catalog.
 */
public interface ProductService {
    /**
     * Returns the common catalog and the products of the household, with the brands merchants offer.
     *
     * @param householdId the id of the household
     * @return a list of {@link ProductDetailsDTO}
     */
    List<ProductDetailsDTO> list(UUID householdId);

    /**
     * Adds a product that only the household sees.
     *
     * @param user the logged-in user
     * @param dto  the {@link CreateProductDTO} containing the product data
     * @return {@link ProductDetailsDTO}
     * @throws ProductAlreadyExistsException if a visible product has the same name
     */
    ProductDetailsDTO create(AuthUser user, CreateProductDTO dto);
}
