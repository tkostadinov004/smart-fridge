package bg.sofia.uni.fmi.smartfridge.model.policy;

import bg.sofia.uni.fmi.smartfridge.model.common.UuidV7;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "policy")
public class Policy {

    @Id
    @UuidGenerator(algorithm = UuidV7.class)
    private UUID id;

    private UUID householdId;

    @Enumerated(EnumType.STRING)
    private AutonomyLevel autonomyLevel;

    private BigDecimal semiAutoLimit;
    private BigDecimal orderLimit;
    private BigDecimal dailyBudget;
    private BigDecimal monthlyBudget;
    private int maxPriceIncreasePct;

    @Enumerated(EnumType.STRING)
    private GroupingMode groupingMode;

    private int groupMinItems;
    private BigDecimal groupMinTotal;
    private int reviewWindowMinutes;
    private boolean instantDelivery;
    private LocalDate vacationUntil;
    private boolean mandateActive;
    private Instant mandateGivenAt;

    @Enumerated(EnumType.STRING)
    private PaymentType paymentType;

    private String cardToken;
    private String cardLabel;

    @ElementCollection
    @CollectionTable(name = "policy_merchant", joinColumns = @JoinColumn(name = "policy_id"))
    @Column(name = "merchant_id")
    private Set<UUID> allowedMerchantIds = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "policy_category", joinColumns = @JoinColumn(name = "policy_id"))
    @Column(name = "category")
    @Enumerated(EnumType.STRING)
    private Set<Category> allowedCategories = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "policy_allergen", joinColumns = @JoinColumn(name = "policy_id"))
    @Column(name = "allergen")
    @Enumerated(EnumType.STRING)
    private Set<Allergen> avoidedAllergens = new HashSet<>();

    public UUID getId() {
        return id;
    }

    public UUID getHouseholdId() {
        return householdId;
    }

    public void setHouseholdId(UUID householdId) {
        this.householdId = householdId;
    }

    public AutonomyLevel getAutonomyLevel() {
        return autonomyLevel;
    }

    public void setAutonomyLevel(AutonomyLevel autonomyLevel) {
        this.autonomyLevel = autonomyLevel;
    }

    public BigDecimal getSemiAutoLimit() {
        return semiAutoLimit;
    }

    public void setSemiAutoLimit(BigDecimal semiAutoLimit) {
        this.semiAutoLimit = semiAutoLimit;
    }

    public BigDecimal getOrderLimit() {
        return orderLimit;
    }

    public void setOrderLimit(BigDecimal orderLimit) {
        this.orderLimit = orderLimit;
    }

    public BigDecimal getDailyBudget() {
        return dailyBudget;
    }

    public void setDailyBudget(BigDecimal dailyBudget) {
        this.dailyBudget = dailyBudget;
    }

    public BigDecimal getMonthlyBudget() {
        return monthlyBudget;
    }

    public void setMonthlyBudget(BigDecimal monthlyBudget) {
        this.monthlyBudget = monthlyBudget;
    }

    public int getMaxPriceIncreasePct() {
        return maxPriceIncreasePct;
    }

    public void setMaxPriceIncreasePct(int maxPriceIncreasePct) {
        this.maxPriceIncreasePct = maxPriceIncreasePct;
    }

    public GroupingMode getGroupingMode() {
        return groupingMode;
    }

    public void setGroupingMode(GroupingMode groupingMode) {
        this.groupingMode = groupingMode;
    }

    public int getGroupMinItems() {
        return groupMinItems;
    }

    public void setGroupMinItems(int groupMinItems) {
        this.groupMinItems = groupMinItems;
    }

    public BigDecimal getGroupMinTotal() {
        return groupMinTotal;
    }

    public void setGroupMinTotal(BigDecimal groupMinTotal) {
        this.groupMinTotal = groupMinTotal;
    }

    public int getReviewWindowMinutes() {
        return reviewWindowMinutes;
    }

    public void setReviewWindowMinutes(int reviewWindowMinutes) {
        this.reviewWindowMinutes = reviewWindowMinutes;
    }

    public boolean isInstantDelivery() {
        return instantDelivery;
    }

    public void setInstantDelivery(boolean instantDelivery) {
        this.instantDelivery = instantDelivery;
    }

    public LocalDate getVacationUntil() {
        return vacationUntil;
    }

    public void setVacationUntil(LocalDate vacationUntil) {
        this.vacationUntil = vacationUntil;
    }

    public boolean isMandateActive() {
        return mandateActive;
    }

    public void setMandateActive(boolean mandateActive) {
        this.mandateActive = mandateActive;
    }

    public Instant getMandateGivenAt() {
        return mandateGivenAt;
    }

    public void setMandateGivenAt(Instant mandateGivenAt) {
        this.mandateGivenAt = mandateGivenAt;
    }

    public PaymentType getPaymentType() {
        return paymentType;
    }

    public void setPaymentType(PaymentType paymentType) {
        this.paymentType = paymentType;
    }

    public String getCardToken() {
        return cardToken;
    }

    public void setCardToken(String cardToken) {
        this.cardToken = cardToken;
    }

    public String getCardLabel() {
        return cardLabel;
    }

    public void setCardLabel(String cardLabel) {
        this.cardLabel = cardLabel;
    }

    public Set<UUID> getAllowedMerchantIds() {
        return allowedMerchantIds;
    }

    public void setAllowedMerchantIds(Set<UUID> allowedMerchantIds) {
        this.allowedMerchantIds = allowedMerchantIds;
    }

    public Set<Category> getAllowedCategories() {
        return allowedCategories;
    }

    public void setAllowedCategories(Set<Category> allowedCategories) {
        this.allowedCategories = allowedCategories;
    }

    public Set<Allergen> getAvoidedAllergens() {
        return avoidedAllergens;
    }

    public void setAvoidedAllergens(Set<Allergen> avoidedAllergens) {
        this.avoidedAllergens = avoidedAllergens;
    }
}
