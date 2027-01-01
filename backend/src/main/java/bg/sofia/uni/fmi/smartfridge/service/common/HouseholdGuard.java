package bg.sofia.uni.fmi.smartfridge.service.common;

import bg.sofia.uni.fmi.smartfridge.exception.household.HouseholdNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.Household;
import bg.sofia.uni.fmi.smartfridge.repository.HouseholdRepository;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Serializes the changes to a household.
 *
 * <p>Every operation that changes the data of a household locks the household row first, so that concurrent
 * requests and the scheduler cannot interleave.</p>
 */
@Component
public class HouseholdGuard {

    private final HouseholdRepository households;

    public HouseholdGuard(HouseholdRepository households) {
        this.households = households;
    }

    /**
     * Locks a household for writing until the end of the current transaction.
     *
     * @param householdId the id of the household
     * @return the locked {@link Household}
     * @throws HouseholdNotFoundException if the household does not exist
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Household lock(UUID householdId) {
        return households.lockById(householdId).orElseThrow(() -> new HouseholdNotFoundException(ExceptionMessages.Household.householdNotFound()));
    }
}
