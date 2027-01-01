package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.journal.Notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findTop60ByHouseholdIdAndDismissedAtIsNullOrderByIdDesc(UUID householdId);

    Optional<Notification> findByIdAndHouseholdId(UUID id, UUID householdId);

    boolean existsByHouseholdIdAndDedupeKey(UUID householdId, String dedupeKey);

    List<Notification> findByHouseholdIdAndOrderId(UUID householdId, UUID orderId);

    List<Notification> findByHouseholdIdAndReadAtIsNull(UUID householdId);
}
