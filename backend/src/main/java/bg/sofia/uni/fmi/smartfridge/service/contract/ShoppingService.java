package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.ShoppingListDTO;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.ShoppingItemAlreadyOrderedException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.ShoppingItemNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Service contract for the shopping list.
 */
public interface ShoppingService {
    /**
     * Returns the low products, the shopping list and the merchant comparison. The comparison covers what the user
     * would order now.
     *
     * @param user the logged-in user
     * @return {@link ShoppingListDTO}
     */
    ShoppingListDTO get(AuthUser user);

    /**
     * Adds a product to the shopping list.
     *
     * @param user      the logged-in user
     * @param productId the id of the product
     * @param quantity  the quantity
     * @param note      an optional note
     * @throws ProductNotFoundException if the product is not visible to the household
     */
    void add(AuthUser user, UUID productId, BigDecimal quantity, String note);

    /**
     * Adds a product to the shopping list. Items from the owner are accepted, items from members are suggestions.
     *
     * @param user     the logged-in user
     * @param product  the product
     * @param quantity the quantity
     * @param note     an optional note
     */
    void put(AuthUser user, Product product, BigDecimal quantity, String note);

    /**
     * Accepts a suggestion of a member.
     *
     * @param user   the logged-in user
     * @param itemId the id of the item
     * @throws NotHouseholdOwnerException    if the user is not the owner
     * @throws ShoppingItemNotFoundException if the item does not belong to the household
     */
    void accept(AuthUser user, UUID itemId);

    /**
     * Removes an item. Members can only remove suggestions.
     *
     * @param user   the logged-in user
     * @param itemId the id of the item
     * @throws ShoppingItemNotFoundException       if the item does not belong to the household
     * @throws ShoppingItemAlreadyOrderedException if the item is already in an order
     * @throws NotHouseholdOwnerException          if a member removes an accepted item
     */
    void remove(AuthUser user, UUID itemId);
}
