package bg.sofia.uni.fmi.smartfridge.model.shopping;

import bg.sofia.uni.fmi.smartfridge.model.common.UuidV7;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "shopping_item")
public class ShoppingItem {

    @Id
    @UuidGenerator(algorithm = UuidV7.class)
    private UUID id;

    private UUID householdId;

    @ManyToOne(fetch = FetchType.LAZY)
    private Product product;

    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    private ShoppingStatus status;

    private boolean suggested;

    private String addedBy;
    private String note;
    private UUID orderId;
    private Instant createdAt;

    /**
     * Puts the item back on the shopping list after it leaves an order. An item the owner has never accepted becomes
     * a suggestion again, so it cannot end up in an automatic order.
     */
    public void returnToList() {
        status = suggested ? ShoppingStatus.PROPOSED : ShoppingStatus.ACCEPTED;
        orderId = null;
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

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public ShoppingStatus getStatus() {
        return status;
    }

    public void setStatus(ShoppingStatus status) {
        this.status = status;
    }

    public boolean isSuggested() {
        return suggested;
    }

    public void setSuggested(boolean suggested) {
        this.suggested = suggested;
    }

    public String getAddedBy() {
        return addedBy;
    }

    public void setAddedBy(String addedBy) {
        this.addedBy = addedBy;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
