package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.NothingToOrderException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner;

import java.math.BigDecimal;
import java.util.List;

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
    List<Long> evaluate(Long householdId);

    /**
     * Orders the low products and the shopping list now, after approval.
     *
     * @param user     the logged-in user
     * @param maxTotal the most the orders may cost, or {@code null} for no limit
     * @return the ids of the created orders
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws NothingToOrderException    if the list is empty or no merchant can fulfil it
     */
    List<Long> orderNow(AuthUser user, BigDecimal maxTotal);

    /**
     * Compares what each allowed merchant would charge for what is needed now.
     *
     * @param householdId the id of the household
     * @return the quotes, best first
     */
    List<BasketPlanner.Quote> compare(Long householdId);
}
