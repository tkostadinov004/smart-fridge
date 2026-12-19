package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FridgeItemRepository extends JpaRepository<FridgeItem, Long> {

    @Query("select i from FridgeItem i join fetch i.product where i.householdId = :hid order by i.id")
    List<FridgeItem> findByHousehold(@Param("hid") Long householdId);

    @Query("select i from FridgeItem i join fetch i.product where i.householdId = :hid and i.product.id = :pid order by i.id")
    List<FridgeItem> findByProduct(@Param("hid") Long householdId, @Param("pid") Long productId);

    Optional<FridgeItem> findByIdAndHouseholdId(Long id, Long householdId);

    @Query("select i from FridgeItem i join fetch i.product where i.householdId = :hid and i.expiresOn <= :until order by i.expiresOn")
    List<FridgeItem> findExpiring(@Param("hid") Long householdId, @Param("until") LocalDate until);
}
