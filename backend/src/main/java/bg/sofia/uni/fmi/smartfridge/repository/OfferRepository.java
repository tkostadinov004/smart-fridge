package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface OfferRepository extends JpaRepository<Offer, Long> {

    @Query("select o from Offer o join fetch o.merchant join fetch o.product where o.product.id in :productIds order by o.id")
    List<Offer> findForProducts(@Param("productIds") Collection<Long> productIds);

    @Modifying
    @Query("update Offer o set o.stock = o.stock - :packs where o.id = :id and o.stock >= :packs")
    int takeStock(@Param("id") Long id, @Param("packs") int packs);

    @Modifying
    @Query("update Offer o set o.stock = o.stock + :packs where o.id = :id")
    int returnStock(@Param("id") Long id, @Param("packs") int packs);
}
