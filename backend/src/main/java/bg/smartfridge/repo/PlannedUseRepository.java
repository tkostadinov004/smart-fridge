package bg.smartfridge.repo;

import bg.smartfridge.domain.PlanStatus;
import bg.smartfridge.domain.PlannedUse;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlannedUseRepository extends JpaRepository<PlannedUse, Long> {

    List<PlannedUse> findByHouseholdIdAndStatusOrderByPlannedFor(Long householdId, PlanStatus status);

    Optional<PlannedUse> findByIdAndHouseholdId(Long id, Long householdId);
}
