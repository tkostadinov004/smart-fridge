package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FridgeItemRepository extends JpaRepository<FridgeItem, UUID> {

    /**
     * Returns all batches in the fridge of a household, with their products.
     *
     * @param householdId the id of the household
     * @return a list of {@link FridgeItem}
     */
    @Query("select i from FridgeItem i join fetch i.product where i.householdId = :hid order by i.id")
    List<FridgeItem> findByHousehold(@Param("hid") UUID householdId);

    /**
     * Returns the batches of a product in the fridge of a household.
     *
     * @param householdId the id of the household
     * @param productId   the id of the product
     * @return a list of {@link FridgeItem}
     */
    @Query("select i from FridgeItem i join fetch i.product where i.householdId = :hid and i.product.id = :pid order by i.id")
    List<FridgeItem> findByProduct(@Param("hid") UUID householdId, @Param("pid") UUID productId);

    Optional<FridgeItem> findByIdAndHouseholdId(UUID id, UUID householdId);

    /**
     * Returns the batches that expire on or before a date, the earliest first.
     *
     * @param householdId the id of the household
     * @param until       the last expiry date, inclusive
     * @return a list of {@link FridgeItem}
     */
    @Query("select i from FridgeItem i join fetch i.product where i.householdId = :hid and i.expiresOn <= :until order by i.expiresOn")
    List<FridgeItem> findExpiring(@Param("hid") UUID householdId, @Param("until") LocalDate until);
}
