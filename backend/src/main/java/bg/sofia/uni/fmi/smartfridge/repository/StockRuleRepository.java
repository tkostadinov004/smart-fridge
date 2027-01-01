package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StockRuleRepository extends JpaRepository<StockRule, UUID> {

    /**
     * Returns all refill rules of a household, with their products.
     *
     * @param householdId the id of the household
     * @return a list of {@link StockRule}
     */
    @Query("select r from StockRule r join fetch r.product where r.householdId = :hid order by r.id")
    List<StockRule> findByHousehold(@Param("hid") UUID householdId);

    /**
     * Finds the refill rule of a product in a household.
     *
     * @param householdId the id of the household
     * @param productId   the id of the product
     * @return the rule, or an empty {@link Optional} if the product has none
     */
    @Query("select r from StockRule r join fetch r.product where r.householdId = :hid and r.product.id = :pid")
    Optional<StockRule> findByProduct(@Param("hid") UUID householdId, @Param("pid") UUID productId);
}
