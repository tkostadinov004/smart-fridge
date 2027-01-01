package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeEvent;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface FridgeEventRepository extends JpaRepository<FridgeEvent, UUID> {

    /**
     * Returns the fridge events of a household since a moment, newest first, with their products.
     *
     * @param householdId the id of the household
     * @param since       the earliest moment, inclusive
     * @return a list of {@link FridgeEvent}
     */
    @Query("select e from FridgeEvent e join fetch e.product where e.householdId = :hid and e.occurredAt >= :since order by e.id desc")
    List<FridgeEvent> findSince(@Param("hid") UUID householdId, @Param("since") Instant since);
}
