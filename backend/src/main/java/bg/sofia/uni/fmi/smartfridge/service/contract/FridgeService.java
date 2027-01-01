package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.exception.fridge.BatchNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.fridge.InsufficientFridgeStockException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Service contract for changing what is in the fridge.
 */
public interface FridgeService {
    /**
     * Puts a new batch of a product in the fridge.
     *
     * @param user      the logged-in user
     * @param productId the id of the product
     * @param quantity  the quantity in the unit of the product
     * @param brand     the brand, or {@code null}
     * @param expiresOn the expiry date, or {@code null} to use the shelf life of the product
     * @throws ProductNotFoundException if the product is not visible to the household
     */
    void add(AuthUser user, UUID productId, BigDecimal quantity, String brand, LocalDate expiresOn);

    /**
     * Takes a quantity of a product out of the fridge, from the batches that expire first.
     *
     * @param user       the logged-in user
     * @param productId  the id of the product
     * @param quantity   the quantity to take
     * @param thrownAway whether the product was thrown away rather than used
     * @param note       an optional note
     * @throws InsufficientFridgeStockException if the fridge has less than {@code quantity}
     */
    void consume(AuthUser user, UUID productId, BigDecimal quantity, boolean thrownAway, String note);

    /**
     * Corrects the quantity and the expiry date of a batch. A quantity of 0 removes the batch.
     *
     * @param user      the logged-in user
     * @param itemId    the id of the batch
     * @param quantity  the actual quantity
     * @param expiresOn the actual expiry date
     * @throws BatchNotFoundException if the batch does not belong to the household
     */
    void correct(AuthUser user, UUID itemId, BigDecimal quantity, LocalDate expiresOn);

    /**
     * Takes a quantity of a product out of the fridge and records it with the given event type. Must run inside a
     * transaction that holds the household lock.
     *
     * @param user      the user who takes the product
     * @param productId the id of the product
     * @param quantity  the quantity to take
     * @param type      the {@link EventType} to record
     * @param note      an optional note
     * @throws InsufficientFridgeStockException if the fridge has less than {@code quantity}
     */
    void take(AuthUser user, UUID productId, BigDecimal quantity, EventType type, String note);

    /**
     * Stores a new batch and records it with the given event type.
     *
     * @param householdId the id of the household
     * @param product     the product
     * @param quantity    the quantity
     * @param brand       the brand, or {@code null}
     * @param expiresOn   the expiry date, or {@code null} to use the shelf life of the product
     * @param type        the {@link EventType} to record
     * @param actor       who stored the batch
     * @param note        an optional note
     */
    void store(UUID householdId, Product product, BigDecimal quantity, String brand, LocalDate expiresOn,
               EventType type, String actor, String note);
}
