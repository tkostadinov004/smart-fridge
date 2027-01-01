package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    /**
     * Returns the common catalog together with the products of a household, by name.
     *
     * @param householdId the id of the household
     * @return a list of {@link Product}
     */
    @Query("select p from Product p where p.householdId is null or p.householdId = :hid order by p.name")
    List<Product> findVisible(@Param("hid") UUID householdId);

    /**
     * Finds a product that is in the common catalog or belongs to a household.
     *
     * @param householdId the id of the household
     * @param id          the id of the product
     * @return the product, or an empty {@link Optional} if the household cannot see it
     */
    @Query("select p from Product p where p.id = :id and (p.householdId is null or p.householdId = :hid)")
    Optional<Product> findVisibleById(@Param("hid") UUID householdId, @Param("id") UUID id);
}
