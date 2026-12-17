package bg.smartfridge.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/** Правило за автоматично зареждане на един продукт. */
@Entity
@Table(name = "stock_rule")
public class StockRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long householdId;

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

    /** Минимум 0 означава „не поръчвай автоматично“. */
    public boolean isAutomatic() {
        return minQuantity.signum() > 0;
    }

    public Long getId() {
        return id;
    }

    public Long getHouseholdId() {
        return householdId;
    }

    public void setHouseholdId(Long householdId) {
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
