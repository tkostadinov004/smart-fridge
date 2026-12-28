package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.recipe.PlanStatus;
import bg.sofia.uni.fmi.smartfridge.model.recipe.PlannedUse;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlannedUseRepository extends JpaRepository<PlannedUse, Long> {

    List<PlannedUse> findByHouseholdIdAndStatusOrderByPlannedFor(Long householdId, PlanStatus status);

    Optional<PlannedUse> findByIdAndHouseholdId(Long id, Long householdId);

    boolean existsByRecipeIdAndStatus(Long recipeId, PlanStatus status);
}
