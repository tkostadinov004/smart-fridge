package bg.smartfridge.repository;

import bg.smartfridge.model.journal.AuditEntry;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {

    List<AuditEntry> findTop200ByHouseholdIdOrderByIdDesc(Long householdId);
}
