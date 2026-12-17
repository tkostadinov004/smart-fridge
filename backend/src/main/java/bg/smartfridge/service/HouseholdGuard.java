package bg.smartfridge.service;

import bg.smartfridge.domain.Household;
import bg.smartfridge.repo.HouseholdRepository;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Подрежда промените в едно домакинство една след друга.
 * Извиква се като първа стъпка в транзакцията, преди да се прочете каквото и да е друго.
 */
@Component
public class HouseholdGuard {

    private final HouseholdRepository households;

    public HouseholdGuard(HouseholdRepository households) {
        this.households = households;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Household lock(Long householdId) {
        return households.lockById(householdId).orElseThrow(() -> BusinessException.notFound("Домакинството"));
    }
}
