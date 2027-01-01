package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface OfferRepository extends JpaRepository<Offer, UUID> {

    /**
     * Returns the offers of all merchants for some products, with their merchants and products.
     *
     * @param productIds the ids of the products
     * @return a list of {@link Offer}
     */
    @Query("select o from Offer o join fetch o.merchant join fetch o.product where o.product.id in :productIds order by o.id")
    List<Offer> findForProducts(@Param("productIds") Collection<UUID> productIds);

    /**
     * Reserves packs of an offer if the merchant has enough of them.
     *
     * @param id    the id of the offer
     * @param packs the number of packs
     * @return {@code 1} if the packs were reserved, {@code 0} if the merchant does not have enough
     */
    @Modifying
    @Query("update Offer o set o.stock = o.stock - :packs where o.id = :id and o.stock >= :packs")
    int takeStock(@Param("id") UUID id, @Param("packs") int packs);

    /**
     * Returns reserved packs to the stock of an offer.
     *
     * @param id    the id of the offer
     * @param packs the number of packs
     * @return the number of updated offers
     */
    @Modifying
    @Query("update Offer o set o.stock = o.stock + :packs where o.id = :id")
    int returnStock(@Param("id") UUID id, @Param("packs") int packs);
}
