package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeEventDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.StockDetailsDTO;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for reading the fridge.
 */
public interface FridgeViewService {
    /**
     * Returns the stock of every product that is in the fridge or has a refill rule.
     *
     * @param householdId the id of the household
     * @return a list of {@link StockDetailsDTO}
     */
    List<StockDetailsDTO> stock(UUID householdId);

    /**
     * Returns the fridge history of the last 30 days, newest first, at most 200 entries.
     *
     * @param householdId the id of the household
     * @return a list of {@link FridgeEventDTO}
     */
    List<FridgeEventDTO> events(UUID householdId);
}
