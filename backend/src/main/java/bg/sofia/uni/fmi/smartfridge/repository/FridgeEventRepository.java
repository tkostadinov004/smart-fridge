package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeEvent;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface FridgeEventRepository extends JpaRepository<FridgeEvent, Long> {

    @Query("select e from FridgeEvent e join fetch e.product where e.householdId = :hid and e.occurredAt >= :since order by e.id desc")
    List<FridgeEvent> findSince(@Param("hid") Long householdId, @Param("since") Instant since);
}
