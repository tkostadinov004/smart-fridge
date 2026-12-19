package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShoppingItemRepository extends JpaRepository<ShoppingItem, Long> {

    /**
     * Returns the shopping list items of a household in some statuses, with their products.
     *
     * @param householdId the id of the household
     * @param statuses    the statuses
     * @return a list of {@link ShoppingItem}
     */
    @Query("select s from ShoppingItem s join fetch s.product where s.householdId = :hid and s.status in :statuses order by s.id")
    List<ShoppingItem> findByStatuses(@Param("hid") Long householdId, @Param("statuses") Collection<ShoppingStatus> statuses);

    Optional<ShoppingItem> findByIdAndHouseholdId(Long id, Long householdId);

    List<ShoppingItem> findByOrderId(Long orderId);
}
