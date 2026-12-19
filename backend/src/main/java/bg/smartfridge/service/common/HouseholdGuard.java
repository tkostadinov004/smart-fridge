package bg.smartfridge.service.common;

import bg.smartfridge.exception.household.HouseholdNotFoundException;
import bg.smartfridge.model.Household;
import bg.smartfridge.repository.HouseholdRepository;
import bg.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class HouseholdGuard {

    private final HouseholdRepository households;

    public HouseholdGuard(HouseholdRepository households) {
        this.households = households;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Household lock(Long householdId) {
        return households.lockById(householdId).orElseThrow(() -> new HouseholdNotFoundException(ExceptionMessages.Household.householdNotFound()));
    }
}
