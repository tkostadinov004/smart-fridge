package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.input.policy.ChangePaymentDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SavePolicyDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SaveStockRuleDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.policy.PolicyDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongPasswordException;
import bg.sofia.uni.fmi.smartfridge.exception.policy.PolicyNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.Household;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.GroupingMode;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.repository.MerchantRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.StockRuleRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.common.PasswordCheck;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.provider.PaymentProvider;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.MERCHANT_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.PASSWORD;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.household;
import static bg.sofia.uni.fmi.smartfridge.TestData.merchant;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.order;
import static bg.sofia.uni.fmi.smartfridge.TestData.policy;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.stockRule;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class PolicyServiceImplTests {
    private static final SavePolicyDTO SAVE_POLICY = new SavePolicyDTO(AutonomyLevel.SEMI_AUTO, new BigDecimal("20"),
            new BigDecimal("50"), new BigDecimal("60"), new BigDecimal("200"), 10, GroupingMode.GROUPED, 4,
            new BigDecimal("25"), 30, true, Set.of(MERCHANT_ID), Set.of(Category.DAIRY), Set.of(Allergen.NUTS), PASSWORD);

    @Mock
    private HouseholdGuard guard;
    @Mock
    private PolicyRepository policies;
    @Mock
    private StockRuleRepository rules;
    @Mock
    private MerchantRepository merchants;
    @Mock
    private ProductRepository products;
    @Mock
    private PurchaseOrderRepository orders;
    @Mock
    private PaymentProvider provider;
    @Mock
    private PasswordCheck passwords;
    @Mock
    private JournalService journal;

    private PolicyServiceImpl service;

    private Policy policy;

    @BeforeEach
    void setUp() {
        service = new PolicyServiceImpl(guard, policies, rules, merchants, products, orders, provider, passwords,
                journal, CLOCK);
        policy = policy();
    }

    @Test
    void testGet_ThrowsWhenHouseholdHasNoPolicy() {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(HOUSEHOLD_ID))
                .hasMessage(ExceptionMessages.Policy.policyNotFound())
                .isExactlyInstanceOf(PolicyNotFoundException.class);
    }

    @Test
    void testGet_ReturnsPolicyWithAllMerchants() {
        foundPolicy();
        when(merchants.findAll()).thenReturn(List.of(shop(), merchant(uuid(2), "Market", "2", "50", "5")));

        PolicyDetailsDTO result = service.get(HOUSEHOLD_ID);

        assertEquals(2, result.merchants().size());
        assertEquals(AutonomyLevel.AUTONOMOUS, result.autonomyLevel());
    }

    @Test
    void testSave_ThrowsForMember() {
        assertThatThrownBy(() -> service.save(MEMBER, SAVE_POLICY))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);

        verifyNoInteractions(passwords, policies);
    }

    @Test
    void testSave_ThrowsOnWrongPassword() {
        doThrow(new WrongPasswordException(ExceptionMessages.Auth.wrongPassword())).when(passwords).confirm(OWNER, PASSWORD);

        assertThatThrownBy(() -> service.save(OWNER, SAVE_POLICY))
                .hasMessage(ExceptionMessages.Auth.wrongPassword())
                .isExactlyInstanceOf(WrongPasswordException.class);

        verifyNoInteractions(policies);
    }

    @Test
    void testSave_ThrowsOnUnknownMerchant() {
        foundPolicy();
        when(merchants.findAll()).thenReturn(List.of(merchant(uuid(2), "Market", "2", "50", "5")));

        assertThatThrownBy(() -> service.save(OWNER, SAVE_POLICY))
                .hasMessage(ExceptionMessages.Policy.unknownMerchant())
                .isExactlyInstanceOf(InvalidRequestException.class);

        assertEquals(AutonomyLevel.AUTONOMOUS, policy.getAutonomyLevel());
    }

    @Test
    void testSave_ReplacesRules() {
        policy.getAllowedMerchantIds().add(uuid(99));
        policy.getAllowedCategories().add(Category.ALCOHOL);
        foundPolicy();
        when(merchants.findAll()).thenReturn(List.of(shop()));

        service.save(OWNER, SAVE_POLICY);

        assertEquals(AutonomyLevel.SEMI_AUTO, policy.getAutonomyLevel());
        assertThat(policy.getSemiAutoLimit()).isEqualByComparingTo("20");
        assertThat(policy.getOrderLimit()).isEqualByComparingTo("50");
        assertThat(policy.getDailyBudget()).isEqualByComparingTo("60");
        assertThat(policy.getMonthlyBudget()).isEqualByComparingTo("200");
        assertEquals(10, policy.getMaxPriceIncreasePct());
        assertEquals(GroupingMode.GROUPED, policy.getGroupingMode());
        assertEquals(4, policy.getGroupMinItems());
        assertThat(policy.getGroupMinTotal()).isEqualByComparingTo("25");
        assertEquals(30, policy.getReviewWindowMinutes());
        assertTrue(policy.isInstantDelivery());
        assertEquals(Set.of(MERCHANT_ID), policy.getAllowedMerchantIds());
        assertEquals(Set.of(Category.DAIRY), policy.getAllowedCategories());
        assertEquals(Set.of(Allergen.NUTS), policy.getAvoidedAllergens());
        verify(guard, times(1)).lock(HOUSEHOLD_ID);
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Rules changed",
                "Before: Autonomous, order up to 80,00 €, day up to 100,00 €, month up to 400,00 €. "
                        + "Now: Semi-automatic, order up to 50,00 €, day up to 60,00 €, month up to 200,00 €.", null);
    }

    @Test
    void testChangePayment_RegistersCard() {
        foundPolicy();
        when(provider.register("ok")).thenReturn(new PaymentProvider.Card("tok", "Card 4242"));

        service.changePayment(OWNER, new ChangePaymentDTO(PaymentType.CARD, "ok", PASSWORD));

        assertEquals(PaymentType.CARD, policy.getPaymentType());
        assertEquals("tok", policy.getCardToken());
        assertEquals("Card 4242", policy.getCardLabel());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Payment method changed", "Card 4242", null);
    }

    @Test
    void testChangePayment_WalletForgetsCard() {
        policy.setPaymentType(PaymentType.CARD);
        policy.setCardToken("tok");
        policy.setCardLabel("Card 4242");
        foundPolicy();

        service.changePayment(OWNER, new ChangePaymentDTO(PaymentType.WALLET, null, PASSWORD));

        assertEquals(PaymentType.WALLET, policy.getPaymentType());
        assertNull(policy.getCardToken());
        assertNull(policy.getCardLabel());
        verifyNoInteractions(provider);
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Payment method changed", "Wallet", null);
    }

    @Test
    void testChangePayment_Cash() {
        foundPolicy();

        service.changePayment(OWNER, new ChangePaymentDTO(PaymentType.CASH, null, PASSWORD));

        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Payment method changed", "Cash on delivery", null);
    }

    @Test
    void testGiveMandate_ActivatesAutomaticPayments() {
        foundPolicy();

        service.giveMandate(OWNER, PASSWORD);

        assertTrue(policy.isMandateActive());
        assertEquals(NOW, policy.getMandateGivenAt());
        verify(passwords, times(1)).confirm(OWNER, PASSWORD);
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Consent given",
                "The system may pay on its own within the rules: Autonomous, order up to 80,00 €, day up to 100,00 €, "
                        + "month up to 400,00 €.", null);
    }

    @Test
    void testStopPayments_ThrowsForMember() {
        assertThatThrownBy(() -> service.stopPayments(MEMBER))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);
    }

    @Test
    void testStopPayments_ScheduledOrdersWaitForApproval() {
        policy.setMandateActive(true);
        PurchaseOrder scheduled = order(ORDER_ID, shop(), OrderStatus.SCHEDULED);
        scheduled.setReviewUntil(NOW);
        foundPolicy();
        when(orders.findByStatuses(HOUSEHOLD_ID, EnumSet.of(OrderStatus.SCHEDULED))).thenReturn(List.of(scheduled));

        service.stopPayments(OWNER);

        assertFalse(policy.isMandateActive());
        assertEquals(OrderStatus.AWAITING_APPROVAL, scheduled.getStatus());
        assertNull(scheduled.getReviewUntil());
        assertEquals("Automatic payments were stopped by Owner.", scheduled.getDecisionNote());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Automatic payments stopped",
                "Consent withdrawn. Orders now waiting for approval: 1.", null);
        verify(journal, times(1)).notify(HOUSEHOLD_ID, NotificationType.PAYMENT, "Automatic payments are stopped",
                "Nothing will be paid without your approval until you give consent again.", null);
    }

    @Test
    void testSetVacation_ThrowsForMember() {
        assertThatThrownBy(() -> service.setVacation(MEMBER, TODAY))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);
    }

    @Test
    void testSetVacation_ThrowsOnDateInThePast() {
        assertThatThrownBy(() -> service.setVacation(OWNER, TODAY.minusDays(1)))
                .hasMessage(ExceptionMessages.dateInThePast())
                .isExactlyInstanceOf(InvalidRequestException.class);

        verifyNoInteractions(policies);
    }

    @Test
    void testSetVacation_StopsOrdersUntilDate() {
        foundPolicy();

        service.setVacation(OWNER, TODAY.plusDays(5));

        assertEquals(TODAY.plusDays(5), policy.getVacationUntil());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Vacation mode",
                "No automatic orders until 20.03.2026 inclusive.", null);
    }

    @Test
    void testSetVacation_TurnsVacationOff() {
        policy.setVacationUntil(TODAY);
        foundPolicy();

        service.setVacation(OWNER, null);

        assertNull(policy.getVacationUntil());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Vacation mode", "Off.", null);
    }

    @Test
    void testSaveRule_ThrowsForMember() {
        assertThatThrownBy(() -> service.saveRule(MEMBER, MILK_ID, rule("1", RefillMode.UP_TO, "3")))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);
    }

    @Test
    void testSaveRule_ThrowsOnInvisibleProduct() {
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.saveRule(OWNER, MILK_ID, rule("1", RefillMode.UP_TO, "3")))
                .hasMessage(ExceptionMessages.Product.productNotFound())
                .isExactlyInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void testSaveRule_ThrowsWhenTargetIsNotAboveMinimum() {
        foundMilk();

        assertThatThrownBy(() -> service.saveRule(OWNER, MILK_ID, rule("2", RefillMode.UP_TO, "2")))
                .hasMessage(ExceptionMessages.Policy.targetNotAboveMinimum())
                .isExactlyInstanceOf(InvalidRequestException.class);

        verify(rules, never()).save(any());
    }

    @Test
    void testSaveRule_ThrowsWhenFixedRefillAmountIsZero() {
        foundMilk();

        assertThatThrownBy(() -> service.saveRule(OWNER, MILK_ID, rule("1", RefillMode.FIXED, "0")))
                .hasMessage(ExceptionMessages.Policy.missingRefillAmount())
                .isExactlyInstanceOf(InvalidRequestException.class);
    }

    @Test
    void testSaveRule_CreatesRule() {
        Product milk = foundMilk();
        when(rules.findByProduct(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.empty());

        SaveStockRuleDTO dto = new SaveStockRuleDTO(BigDecimal.ONE, RefillMode.UP_TO, new BigDecimal("3"),
                new BigDecimal("2.5"), Set.of("A"));
        service.saveRule(OWNER, MILK_ID, dto);

        ArgumentCaptor<StockRule> captor = ArgumentCaptor.forClass(StockRule.class);
        verify(rules, times(1)).save(captor.capture());
        StockRule saved = captor.getValue();
        assertEquals(HOUSEHOLD_ID, saved.getHouseholdId());
        assertSame(milk, saved.getProduct());
        assertThat(saved.getMinQuantity()).isEqualByComparingTo("1");
        assertEquals(RefillMode.UP_TO, saved.getRefillMode());
        assertThat(saved.getRefillAmount()).isEqualByComparingTo("3");
        assertThat(saved.getMaxUnitPrice()).isEqualByComparingTo("2.5");
        assertEquals(Set.of("A"), saved.getBrands());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Product rule", "\"Milk\": ordered at 1 l or less.", null);
    }

    @Test
    void testSaveRule_UpdatesExistingRuleAndClearsSnooze() {
        Product milk = foundMilk();
        StockRule existing = stockRule(milk, "1", RefillMode.UP_TO, "3");
        existing.setSnoozedUntil(NOW);
        existing.getBrands().add("Old");
        when(rules.findByProduct(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(existing));

        service.saveRule(OWNER, MILK_ID, new SaveStockRuleDTO(new BigDecimal("2"), RefillMode.FIXED, BigDecimal.ONE,
                null, Set.of("New")));

        verify(rules, times(1)).save(existing);
        assertThat(existing.getMinQuantity()).isEqualByComparingTo("2");
        assertEquals(RefillMode.FIXED, existing.getRefillMode());
        assertNull(existing.getSnoozedUntil());
        assertEquals(Set.of("New"), existing.getBrands());
    }

    @Test
    void testSaveRule_ZeroMinimumTurnsAutomaticOrdersOff() {
        foundMilk();
        when(rules.findByProduct(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.empty());

        service.saveRule(OWNER, MILK_ID, rule("0", RefillMode.FIXED, "0"));

        verify(rules, times(1)).save(any());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Product rule",
                "\"Milk\": not ordered automatically.", null);
    }

    @Test
    void testDefaults_AllowsAllMerchantsAndEveryCategoryButAlcohol() {
        Household household = household();
        Merchant shop = shop();

        Policy defaults = PolicyServiceImpl.defaults(household, List.of(shop));

        assertEquals(HOUSEHOLD_ID, defaults.getHouseholdId());
        assertEquals(AutonomyLevel.SEMI_AUTO, defaults.getAutonomyLevel());
        assertEquals(PaymentType.WALLET, defaults.getPaymentType());
        assertFalse(defaults.isMandateActive());
        assertEquals(Set.of(shop.getId()), defaults.getAllowedMerchantIds());
        assertFalse(defaults.getAllowedCategories().contains(Category.ALCOHOL));
        assertEquals(Category.values().length - 1, defaults.getAllowedCategories().size());
        assertTrue(defaults.getAvoidedAllergens().isEmpty());
    }

    private void foundPolicy() {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
    }

    private Product foundMilk() {
        Product milk = milk();
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(milk));
        return milk;
    }

    private static SaveStockRuleDTO rule(String minQuantity, RefillMode mode, String refillAmount) {
        return new SaveStockRuleDTO(new BigDecimal(minQuantity), mode, new BigDecimal(refillAmount), null, Set.of());
    }
}
