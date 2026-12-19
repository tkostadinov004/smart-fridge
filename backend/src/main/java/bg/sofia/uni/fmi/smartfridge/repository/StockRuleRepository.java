package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StockRuleRepository extends JpaRepository<StockRule, Long> {

    @Query("select r from StockRule r join fetch r.product where r.householdId = :hid order by r.id")
    List<StockRule> findByHousehold(@Param("hid") Long householdId);

    @Query("select r from StockRule r join fetch r.product where r.householdId = :hid and r.product.id = :pid")
    Optional<StockRule> findByProduct(@Param("hid") Long householdId, @Param("pid") Long productId);
}
