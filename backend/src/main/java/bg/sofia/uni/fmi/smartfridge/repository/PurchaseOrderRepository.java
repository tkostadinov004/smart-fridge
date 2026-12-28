package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    Optional<PurchaseOrder> findByIdAndHouseholdId(Long id, Long householdId);

    /**
     * Returns all orders of a household, newest first, with their merchants.
     *
     * @param householdId the id of the household
     * @return a list of {@link PurchaseOrder}
     */
    @Query("select o from PurchaseOrder o join fetch o.merchant where o.householdId = :hid order by o.id desc")
    List<PurchaseOrder> findByHousehold(@Param("hid") Long householdId);

    /**
     * Returns the orders of a household in some statuses, with their merchants.
     *
     * @param householdId the id of the household
     * @param statuses    the statuses
     * @return a list of {@link PurchaseOrder}
     */
    @Query("select o from PurchaseOrder o join fetch o.merchant where o.householdId = :hid and o.status in :statuses order by o.id")
    List<PurchaseOrder> findByStatuses(@Param("hid") Long householdId, @Param("statuses") Collection<OrderStatus> statuses);

    /**
     * Returns the orders of a household placed since a moment and now in some statuses.
     *
     * @param householdId the id of the household
     * @param since       the earliest moment of placement, inclusive
     * @param statuses    the statuses
     * @return a list of {@link PurchaseOrder}
     */
    @Query("select distinct o from PurchaseOrder o left join fetch o.lines l left join fetch l.product where o.householdId = :hid and o.placedAt >= :since and o.status in :statuses order by o.id")
    List<PurchaseOrder> findPlacedSince(@Param("hid") Long householdId, @Param("since") Instant since, @Param("statuses") Collection<OrderStatus> statuses);

    /**
     * Returns the ids of the orders in a status whose review time has passed, of all households.
     *
     * @param status the status
     * @param now    the current time
     * @return a list of order ids
     */
    @Query("select o.id from PurchaseOrder o where o.status = :status and o.reviewUntil <= :now order by o.id")
    List<Long> findDueIds(@Param("status") OrderStatus status, @Param("now") Instant now);

    /**
     * Returns the ids of the orders in a status placed before a moment, of all households.
     *
     * @param status the status
     * @param before the latest moment of placement, inclusive
     * @return a list of order ids
     */
    @Query("select o.id from PurchaseOrder o where o.status = :status and o.placedAt <= :before order by o.id")
    List<Long> findPlacedBefore(@Param("status") OrderStatus status, @Param("before") Instant before);
}
