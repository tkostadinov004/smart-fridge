package bg.smartfridge.service.contract;

import bg.smartfridge.dto.input.product.CreateProductDTO;
import bg.smartfridge.dto.output.product.ProductDetailsDTO;
import bg.smartfridge.exception.product.ProductAlreadyExistsException;
import bg.smartfridge.model.auth.AuthUser;

import java.util.List;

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
    List<ProductDetailsDTO> list(Long householdId);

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
