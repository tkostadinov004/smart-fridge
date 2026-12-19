package bg.sofia.uni.fmi.smartfridge.service.common;

import bg.sofia.uni.fmi.smartfridge.exception.household.HouseholdNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.Household;
import bg.sofia.uni.fmi.smartfridge.repository.HouseholdRepository;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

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
