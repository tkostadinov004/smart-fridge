package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.NothingToOrderException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Service contract for turning low stock and the shopping list into orders.
 */
public interface ReplenishmentService {
    /**
     * Creates automatic orders for the products at their minimum and the accepted shopping list, following the
     * grouping mode of the policy. Earlier unchanged drafts are merged into the new orders.
     *
     * @param householdId the id of the household
     * @return the ids of the created orders
     */
    List<UUID> evaluate(UUID householdId);

    /**
     * Orders the low products and the shopping list now. The orders always wait for the approval of the owner. Orders
     * of members also include the suggestions the owner has not accepted yet, and the owner is notified.
     *
     * @param user       the logged-in user
     * @param maxTotal   the most the orders may cost, or {@code null} for no limit
     * @param merchantId the merchant to order from, or {@code null} to let the app choose. What a chosen merchant
     *                   cannot deliver stays on the list.
     * @return the ids of the created orders
     * @throws InvalidRequestException if the chosen merchant is not allowed by the policy
     * @throws NothingToOrderException if the list is empty or no merchant can fulfil it
     */
    List<UUID> orderNow(AuthUser user, BigDecimal maxTotal, UUID merchantId);

    /**
     * Compares what each allowed merchant would charge for what the user would order now.
     *
     * @param user the logged-in user
     * @return the quotes, best first
     */
    List<BasketPlanner.Quote> compare(AuthUser user);
}
