package bg.smartfridge.repo;

import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.domain.PurchaseOrder;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    Optional<PurchaseOrder> findByIdAndHouseholdId(Long id, Long householdId);

    @Query("select o from PurchaseOrder o join fetch o.merchant where o.householdId = :hid order by o.id desc")
    List<PurchaseOrder> findByHousehold(@Param("hid") Long householdId);

    @Query("select o from PurchaseOrder o join fetch o.merchant where o.householdId = :hid and o.status in :statuses order by o.id")
    List<PurchaseOrder> findByStatuses(@Param("hid") Long householdId, @Param("statuses") Collection<OrderStatus> statuses);

    /** Поръчки, платени след даден момент: основа за бюджетите и за засичане на аномалии. */
    @Query("select o from PurchaseOrder o where o.householdId = :hid and o.placedAt >= :since and o.status in :statuses order by o.id")
    List<PurchaseOrder> findPlacedSince(@Param("hid") Long householdId, @Param("since") Instant since, @Param("statuses") Collection<OrderStatus> statuses);

    @Query("select o.id from PurchaseOrder o where o.status = :status and o.reviewUntil <= :now order by o.id")
    List<Long> findDueIds(@Param("status") OrderStatus status, @Param("now") Instant now);

    @Query("select o.id from PurchaseOrder o where o.status = :status and o.placedAt <= :before order by o.id")
    List<Long> findPlacedBefore(@Param("status") OrderStatus status, @Param("before") Instant before);
}
