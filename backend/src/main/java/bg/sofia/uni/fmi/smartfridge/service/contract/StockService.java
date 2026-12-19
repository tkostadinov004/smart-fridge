package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.service.engine.StockLevel;

import java.util.Collection;
import java.util.List;

/**
 * Service contract for computing the stock levels of a household.
 */
public interface StockService {
    /**
     * Returns the stock level of every product that is in the fridge or has a refill rule.
     *
     * @param householdId the id of the household
     * @return a list of {@link StockLevel}
     */
    List<StockLevel> levels(Long householdId);

    /**
     * Returns the stock levels, ignoring the given open orders when computing what is on order.
     *
     * @param householdId     the id of the household
     * @param ignoredOrderIds the ids of the orders to ignore
     * @return a list of {@link StockLevel}
     */
    List<StockLevel> levels(Long householdId, Collection<Long> ignoredOrderIds);
}
