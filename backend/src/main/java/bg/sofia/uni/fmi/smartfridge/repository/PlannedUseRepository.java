package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.recipe.PlanStatus;
import bg.sofia.uni.fmi.smartfridge.model.recipe.PlannedUse;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlannedUseRepository extends JpaRepository<PlannedUse, UUID> {

    List<PlannedUse> findByHouseholdIdAndStatusOrderByPlannedFor(UUID householdId, PlanStatus status);

    Optional<PlannedUse> findByIdAndHouseholdId(UUID id, UUID householdId);
}
