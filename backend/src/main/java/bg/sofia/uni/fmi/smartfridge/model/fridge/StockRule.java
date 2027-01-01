package bg.sofia.uni.fmi.smartfridge.model.fridge;

import bg.sofia.uni.fmi.smartfridge.model.common.UuidV7;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "stock_rule")
public class StockRule {

    @Id
    @UuidGenerator(algorithm = UuidV7.class)
    private UUID id;

    private UUID householdId;

    @ManyToOne(fetch = FetchType.LAZY)
    private Product product;

    private BigDecimal minQuantity;

    @Enumerated(EnumType.STRING)
    private RefillMode refillMode;

    private BigDecimal refillAmount;
    private BigDecimal maxUnitPrice;
    private Instant snoozedUntil;

    @ElementCollection
    @CollectionTable(name = "stock_rule_brand", joinColumns = @JoinColumn(name = "stock_rule_id"))
    @Column(name = "brand")
    private Set<String> brands = new HashSet<>();

    public boolean isAutomatic() {
        return minQuantity.signum() > 0;
    }

    public UUID getId() {
        return id;
    }

    public UUID getHouseholdId() {
        return householdId;
    }

    public void setHouseholdId(UUID householdId) {
        this.householdId = householdId;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public BigDecimal getMinQuantity() {
        return minQuantity;
    }

    public void setMinQuantity(BigDecimal minQuantity) {
        this.minQuantity = minQuantity;
    }

    public RefillMode getRefillMode() {
        return refillMode;
    }

    public void setRefillMode(RefillMode refillMode) {
        this.refillMode = refillMode;
    }

    public BigDecimal getRefillAmount() {
        return refillAmount;
    }

    public void setRefillAmount(BigDecimal refillAmount) {
        this.refillAmount = refillAmount;
    }

    public BigDecimal getMaxUnitPrice() {
        return maxUnitPrice;
    }

    public void setMaxUnitPrice(BigDecimal maxUnitPrice) {
        this.maxUnitPrice = maxUnitPrice;
    }

    public Instant getSnoozedUntil() {
        return snoozedUntil;
    }

    public void setSnoozedUntil(Instant snoozedUntil) {
        this.snoozedUntil = snoozedUntil;
    }

    public Set<String> getBrands() {
        return brands;
    }

    public void setBrands(Set<String> brands) {
        this.brands = brands;
    }
}
