package bg.smartfridge.repository;

import bg.smartfridge.model.policy.Policy;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PolicyRepository extends JpaRepository<Policy, Long> {

    Optional<Policy> findByHouseholdId(Long householdId);
}
