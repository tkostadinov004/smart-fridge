package bg.smartfridge.repository;

import bg.smartfridge.model.recipe.Recipe;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {

    List<Recipe> findByHouseholdIdOrderByName(Long householdId);

    Optional<Recipe> findByIdAndHouseholdId(Long id, Long householdId);
}
