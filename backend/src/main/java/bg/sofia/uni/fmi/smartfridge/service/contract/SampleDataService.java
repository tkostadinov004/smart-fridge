package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;

/**
 * Service contract for filling a new household with sample data.
 */
public interface SampleDataService {
    /**
     * Puts sample products in the fridge and adds sample refill rules, recipes and wallet money.
     *
     * @param user the owner of the new household
     */
    void fill(AuthUser user);
}
