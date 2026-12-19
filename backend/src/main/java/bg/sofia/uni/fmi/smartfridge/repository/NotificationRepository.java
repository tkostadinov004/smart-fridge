package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.journal.Notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop60ByHouseholdIdOrderByIdDesc(Long householdId);

    boolean existsByHouseholdIdAndDedupeKey(Long householdId, String dedupeKey);

    List<Notification> findByHouseholdIdAndOrderId(Long householdId, Long orderId);

    List<Notification> findByHouseholdIdAndReadAtIsNull(Long householdId);
}
