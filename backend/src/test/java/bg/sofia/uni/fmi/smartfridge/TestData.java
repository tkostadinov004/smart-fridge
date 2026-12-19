package bg.sofia.uni.fmi.smartfridge;

import bg.sofia.uni.fmi.smartfridge.model.AppUser;
import bg.sofia.uni.fmi.smartfridge.model.Household;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderOrigin;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.payment.Wallet;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public class TestData {
    public static final ZoneId ZONE = ZoneId.of("Europe/Sofia");
    public static final Instant NOW = Instant.parse("2026-03-15T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZONE);
    public static final LocalDate TODAY = LocalDate.now(CLOCK);

    public static final Long HOUSEHOLD_ID = 10L;
    public static final AuthUser OWNER = new AuthUser(1L, HOUSEHOLD_ID, "Owner", Role.OWNER);
    public static final AuthUser MEMBER = new AuthUser(2L, HOUSEHOLD_ID, "Member", Role.MEMBER);
    public static final String PASSWORD = "password";

    public static final Long MILK_ID = 1L;
    public static final Long BUTTER_ID = 2L;
    public static final Long MERCHANT_ID = 1L;
    public static final Long ORDER_ID = 100L;

    public static <T> T withId(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    public static Product product(Long id, String name, Category category, String unit, int shelfLifeDays) {
        Product product = new Product();
        product.setName(name);
        product.setCategory(category);
        product.setUnit(unit);
        product.setShelfLifeDays(shelfLifeDays);
        return withId(product, id);
    }

    public static Product milk() {
        return product(MILK_ID, "Milk", Category.DAIRY, "l", 7);
    }

    public static Product butter() {
        return product(BUTTER_ID, "Butter", Category.DAIRY, "kg", 30);
    }

    public static Household household() {
        Household household = new Household();
        household.setName("Home");
        household.setAddress("1 Main Street");
        household.setInviteCode("ABCD2345");
        return withId(household, HOUSEHOLD_ID);
    }

    public static AppUser appUser(Long id, String name, String email, Role role) {
        AppUser user = new AppUser();
        user.setHouseholdId(HOUSEHOLD_ID);
        user.setDisplayName(name);
        user.setEmail(email);
        user.setPasswordHash("hash");
        user.setRole(role);
        return withId(user, id);
    }

    public static Merchant merchant(Long id, String name, String deliveryFee, String freeDeliveryFrom, String minOrder) {
        Merchant merchant = new Merchant();
        merchant.setName(name);
        merchant.setDeliveryFee(new BigDecimal(deliveryFee));
        merchant.setFreeDeliveryFrom(new BigDecimal(freeDeliveryFrom));
        merchant.setMinOrder(new BigDecimal(minOrder));
        merchant.setDeliveryHours(24);
        return withId(merchant, id);
    }

    public static Merchant shop() {
        return merchant(MERCHANT_ID, "Shop", "3", "30", "5");
    }

    public static Offer offer(Long id, Merchant merchant, Product product, String brand, String packSize, String price,
                              int stock) {
        Offer offer = new Offer();
        offer.setMerchant(merchant);
        offer.setProduct(product);
        offer.setBrand(brand);
        offer.setPackSize(new BigDecimal(packSize));
        offer.setPrice(new BigDecimal(price));
        offer.setStock(stock);
        return withId(offer, id);
    }

    public static FridgeItem fridgeItem(Long id, Product product, String quantity, LocalDate expiresOn) {
        FridgeItem item = new FridgeItem();
        item.setHouseholdId(HOUSEHOLD_ID);
        item.setProduct(product);
        item.setQuantity(new BigDecimal(quantity));
        item.setExpiresOn(expiresOn);
        return withId(item, id);
    }

    public static StockRule stockRule(Product product, String minQuantity, RefillMode mode, String refillAmount) {
        StockRule rule = new StockRule();
        rule.setHouseholdId(HOUSEHOLD_ID);
        rule.setProduct(product);
        rule.setMinQuantity(new BigDecimal(minQuantity));
        rule.setRefillMode(mode);
        rule.setRefillAmount(new BigDecimal(refillAmount));
        return rule;
    }

    public static OrderLine orderLine(Long id, Offer offer, int packs) {
        OrderLine line = new OrderLine();
        line.setOffer(offer);
        line.setProduct(offer.getProduct());
        line.setBrand(offer.getBrand());
        line.setPackSize(offer.getPackSize());
        line.setPackPrice(offer.getPrice());
        line.setPacks(packs);
        return withId(line, id);
    }

    public static PurchaseOrder order(Long id, Merchant merchant, OrderStatus status, OrderLine... lines) {
        PurchaseOrder order = new PurchaseOrder();
        order.setHouseholdId(HOUSEHOLD_ID);
        order.setMerchant(merchant);
        order.setStatus(status);
        order.setOrigin(OrderOrigin.AUTO);
        order.setPaymentType(PaymentType.WALLET);
        BigDecimal subtotal = BigDecimal.ZERO;
        for (OrderLine line : lines) {
            order.addLine(line);
            subtotal = subtotal.add(line.lineTotal());
        }
        order.setSubtotal(subtotal);
        order.setDeliveryFee(BigDecimal.ZERO);
        order.setTotal(subtotal);
        order.setChargedTotal(BigDecimal.ZERO);
        return withId(order, id);
    }

    public static Policy policy() {
        Policy policy = new Policy();
        policy.setHouseholdId(HOUSEHOLD_ID);
        policy.setAutonomyLevel(AutonomyLevel.AUTONOMOUS);
        policy.setSemiAutoLimit(new BigDecimal("30"));
        policy.setOrderLimit(new BigDecimal("80"));
        policy.setDailyBudget(new BigDecimal("100"));
        policy.setMonthlyBudget(new BigDecimal("400"));
        policy.setMaxPriceIncreasePct(15);
        policy.setReviewWindowMinutes(120);
        policy.setPaymentType(PaymentType.WALLET);
        return policy;
    }

    public static Wallet wallet(String balance, String held) {
        Wallet wallet = new Wallet();
        wallet.setHouseholdId(HOUSEHOLD_ID);
        wallet.setBalance(new BigDecimal(balance));
        wallet.setHeld(new BigDecimal(held));
        return wallet;
    }
}
