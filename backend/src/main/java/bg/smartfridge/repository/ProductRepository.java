package bg.smartfridge.repository;

import bg.smartfridge.model.product.Product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query("select p from Product p where p.householdId is null or p.householdId = :hid order by p.name")
    List<Product> findVisible(@Param("hid") Long householdId);

    @Query("select p from Product p where p.id = :id and (p.householdId is null or p.householdId = :hid)")
    Optional<Product> findVisibleById(@Param("hid") Long householdId, @Param("id") Long id);
}
