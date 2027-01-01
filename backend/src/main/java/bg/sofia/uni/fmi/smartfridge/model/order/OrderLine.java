package bg.sofia.uni.fmi.smartfridge.model.order;

import bg.sofia.uni.fmi.smartfridge.model.common.UuidV7;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Entity
@Table(name = "order_line")
public class OrderLine {

    @Id
    @UuidGenerator(algorithm = UuidV7.class)
    private UUID id;

    @JoinColumn(name = "order_id")
    @ManyToOne(fetch = FetchType.LAZY)
    private PurchaseOrder order;

    @ManyToOne(fetch = FetchType.LAZY)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    private Offer offer;

    private String brand;
    private BigDecimal packSize;
    private BigDecimal packPrice;
    private int packs;
    private Integer deliveredPacks;
    private int refundedPacks;
    private String reason;

    public BigDecimal lineTotal() {
        return packPrice.multiply(BigDecimal.valueOf(packs));
    }

    public BigDecimal quantity() {
        return packSize.multiply(BigDecimal.valueOf(packs));
    }

    public BigDecimal unitPrice() {
        return packPrice.divide(packSize, 2, RoundingMode.HALF_UP);
    }

    public UUID getId() {
        return id;
    }

    public PurchaseOrder getOrder() {
        return order;
    }

    public void setOrder(PurchaseOrder order) {
        this.order = order;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public Offer getOffer() {
        return offer;
    }

    public void setOffer(Offer offer) {
        this.offer = offer;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public BigDecimal getPackSize() {
        return packSize;
    }

    public void setPackSize(BigDecimal packSize) {
        this.packSize = packSize;
    }

    public BigDecimal getPackPrice() {
        return packPrice;
    }

    public void setPackPrice(BigDecimal packPrice) {
        this.packPrice = packPrice;
    }

    public int getPacks() {
        return packs;
    }

    public void setPacks(int packs) {
        this.packs = packs;
    }

    public Integer getDeliveredPacks() {
        return deliveredPacks;
    }

    public void setDeliveredPacks(Integer deliveredPacks) {
        this.deliveredPacks = deliveredPacks;
    }

    public int getRefundedPacks() {
        return refundedPacks;
    }

    public void setRefundedPacks(int refundedPacks) {
        this.refundedPacks = refundedPacks;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
