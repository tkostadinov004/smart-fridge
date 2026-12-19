package bg.smartfridge.service;

import bg.smartfridge.dto.input.policy.ChangePaymentDTO;
import bg.smartfridge.dto.input.policy.SavePolicyDTO;
import bg.smartfridge.dto.input.policy.SaveStockRuleDTO;
import bg.smartfridge.dto.output.policy.MerchantDetailsDTO;
import bg.smartfridge.dto.output.policy.PolicyDetailsDTO;
import bg.smartfridge.exception.InvalidRequestException;
import bg.smartfridge.exception.policy.PolicyNotFoundException;
import bg.smartfridge.exception.product.ProductNotFoundException;
import bg.smartfridge.model.Household;
import bg.smartfridge.model.auth.AuthUser;
import bg.smartfridge.model.fridge.StockRule;
import bg.smartfridge.model.journal.NotificationType;
import bg.smartfridge.model.merchant.Merchant;
import bg.smartfridge.model.order.OrderStatus;
import bg.smartfridge.model.order.PurchaseOrder;
import bg.smartfridge.model.payment.PaymentType;
import bg.smartfridge.model.policy.AutonomyLevel;
import bg.smartfridge.model.policy.GroupingMode;
import bg.smartfridge.model.policy.Policy;
import bg.smartfridge.model.product.Category;
import bg.smartfridge.model.product.Product;
import bg.smartfridge.repository.MerchantRepository;
import bg.smartfridge.repository.PolicyRepository;
import bg.smartfridge.repository.ProductRepository;
import bg.smartfridge.repository.PurchaseOrderRepository;
import bg.smartfridge.repository.StockRuleRepository;
import bg.smartfridge.service.common.HouseholdGuard;
import bg.smartfridge.service.common.PasswordCheck;
import bg.smartfridge.service.contract.JournalService;
import bg.smartfridge.service.contract.PolicyService;
import bg.smartfridge.service.provider.PaymentProvider;
import bg.smartfridge.utils.TextUtils;
import bg.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class PolicyServiceImpl implements PolicyService {

    private final HouseholdGuard guard;
    private final PolicyRepository policies;
    private final StockRuleRepository rules;
    private final MerchantRepository merchants;
    private final ProductRepository products;
    private final PurchaseOrderRepository orders;
    private final PaymentProvider provider;
    private final PasswordCheck passwords;
    private final JournalService journal;
    private final Clock clock;

    public PolicyServiceImpl(HouseholdGuard guard, PolicyRepository policies, StockRuleRepository rules,
                             MerchantRepository merchants, ProductRepository products, PurchaseOrderRepository orders,
                             PaymentProvider provider, PasswordCheck passwords, JournalService journal, Clock clock) {
        this.guard = guard;
        this.policies = policies;
        this.rules = rules;
        this.merchants = merchants;
        this.products = products;
        this.orders = orders;
        this.provider = provider;
        this.passwords = passwords;
        this.journal = journal;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @Override
    public PolicyDetailsDTO get(Long householdId) {
        Policy policy = find(householdId);
        List<MerchantDetailsDTO> all = merchants.findAll().stream().map(MerchantDetailsDTO::from).toList();
        return PolicyDetailsDTO.from(policy, all);
    }

    @Override
    public void save(AuthUser user, SavePolicyDTO request) {
        Policy policy = change(user, request.password());
        Set<Long> known = merchants.findAll().stream().map(Merchant::getId).collect(Collectors.toSet());
        if (!known.containsAll(request.allowedMerchantIds())) {
            throw new InvalidRequestException(ExceptionMessages.Policy.unknownMerchant());
        }
        String before = describe(policy);
        policy.setAutonomyLevel(request.autonomyLevel());
        policy.setSemiAutoLimit(request.semiAutoLimit());
        policy.setOrderLimit(request.orderLimit());
        policy.setDailyBudget(request.dailyBudget());
        policy.setMonthlyBudget(request.monthlyBudget());
        policy.setMaxPriceIncreasePct(request.maxPriceIncreasePct());
        policy.setGroupingMode(request.groupingMode());
        policy.setGroupMinItems(request.groupMinItems());
        policy.setGroupMinTotal(request.groupMinTotal());
        policy.setReviewWindowMinutes(request.reviewWindowMinutes());
        policy.setInstantDelivery(request.instantDelivery());
        replace(policy.getAllowedMerchantIds(), request.allowedMerchantIds());
        replace(policy.getAllowedCategories(), request.allowedCategories());
        replace(policy.getAvoidedAllergens(), request.avoidedAllergens());
        journal.audit(user.householdId(), user.name(), "Rules changed",
                "Before: " + before + ". Now: " + describe(policy) + ".", null);
    }

    @Override
    public void changePayment(AuthUser user, ChangePaymentDTO request) {
        Policy policy = change(user, request.password());
        policy.setPaymentType(request.type());
        if (request.type() == PaymentType.CARD) {
            PaymentProvider.Card card = provider.register(request.cardId());
            policy.setCardToken(card.token());
            policy.setCardLabel(card.label());
        } else {
            policy.setCardToken(null);
            policy.setCardLabel(null);
        }
        journal.audit(user.householdId(), user.name(), "Payment method changed", switch (request.type()) {
            case WALLET -> "Wallet";
            case CARD -> policy.getCardLabel();
            case CASH -> "Cash on delivery";
        }, null);
    }

    @Override
    public void giveMandate(AuthUser user, String password) {
        Policy policy = change(user, password);
        policy.setMandateActive(true);
        policy.setMandateGivenAt(clock.instant());
        journal.audit(user.householdId(), user.name(), "Consent given",
                "The system may pay on its own within the rules: " + describe(policy) + ".", null);
    }

    @Override
    public void stopPayments(AuthUser user) {
        user.requireOwner();
        guard.lock(user.householdId());
        Policy policy = find(user.householdId());
        policy.setMandateActive(false);
        List<PurchaseOrder> scheduled = orders.findByStatuses(user.householdId(), EnumSet.of(OrderStatus.SCHEDULED));
        for (PurchaseOrder order : scheduled) {
            order.setStatus(OrderStatus.AWAITING_APPROVAL);
            order.setReviewUntil(null);
            order.setDecisionNote("Automatic payments were stopped by " + user.name() + ".");
        }
        journal.audit(user.householdId(), user.name(), "Automatic payments stopped",
                "Consent withdrawn. Orders now waiting for approval: " + scheduled.size() + ".", null);
        journal.notify(user.householdId(), NotificationType.PAYMENT, "Automatic payments are stopped",
                "Nothing will be paid without your approval until you give consent again.", null);
    }

    @Override
    public void setVacation(AuthUser user, LocalDate until) {
        user.requireOwner();
        guard.lock(user.householdId());
        if (until != null && until.isBefore(LocalDate.now(clock))) {
            throw new InvalidRequestException(ExceptionMessages.dateInThePast());
        }
        find(user.householdId()).setVacationUntil(until);
        journal.audit(user.householdId(), user.name(), "Vacation mode",
                until == null ? "Off." : "No automatic orders until " + TextUtils.date(until) + " inclusive.", null);
    }

    @Override
    public void saveRule(AuthUser user, Long productId, SaveStockRuleDTO request) {
        user.requireOwner();
        guard.lock(user.householdId());
        Product product = products.findVisibleById(user.householdId(), productId)
                .orElseThrow(() -> new ProductNotFoundException(ExceptionMessages.Product.productNotFound()));
        StockRule rule = rules.findByProduct(user.householdId(), productId).orElseGet(() -> {
            StockRule created = new StockRule();
            created.setHouseholdId(user.householdId());
            created.setProduct(product);
            return created;
        });
        boolean automatic = request.minQuantity().signum() > 0;
        switch (request.refillMode()) {
            case UP_TO -> {
                if (automatic && request.refillAmount().compareTo(request.minQuantity()) <= 0) {
                    throw new InvalidRequestException(ExceptionMessages.Policy.targetNotAboveMinimum());
                }
            }
            case FIXED -> {
                if (automatic && request.refillAmount().signum() == 0) {
                    throw new InvalidRequestException(ExceptionMessages.Policy.missingRefillAmount());
                }
            }
        }
        rule.setMinQuantity(request.minQuantity());
        rule.setRefillMode(request.refillMode());
        rule.setRefillAmount(request.refillAmount());
        rule.setMaxUnitPrice(request.maxUnitPrice());
        rule.setSnoozedUntil(null);
        replace(rule.getBrands(), request.brands());
        rules.save(rule);
        journal.audit(user.householdId(), user.name(), "Product rule", "\"" + product.getName() + "\": "
                + (automatic ? "ordered at " + TextUtils.quantity(request.minQuantity(), product.getUnit()) + " or less."
                : "not ordered automatically."), null);
    }

    private Policy change(AuthUser user, String password) {
        user.requireOwner();
        passwords.confirm(user, password);
        guard.lock(user.householdId());
        return find(user.householdId());
    }

    private Policy find(Long householdId) {
        return policies.findByHouseholdId(householdId).orElseThrow(() -> new PolicyNotFoundException(ExceptionMessages.Policy.policyNotFound()));
    }

    private static <T> void replace(Set<T> target, Set<T> values) {
        Set<T> copy = new HashSet<>(values);
        target.retainAll(copy);
        target.addAll(copy);
    }

    private static String describe(Policy policy) {
        return policy.getAutonomyLevel().label() + ", order up to " + TextUtils.money(policy.getOrderLimit()) + ", day up to "
                + TextUtils.money(policy.getDailyBudget()) + ", month up to " + TextUtils.money(policy.getMonthlyBudget());
    }

    public static Policy defaults(Household household, List<Merchant> merchants) {
        Policy policy = new Policy();
        policy.setHouseholdId(household.getId());
        policy.setAutonomyLevel(AutonomyLevel.SEMI_AUTO);
        policy.setSemiAutoLimit(new BigDecimal("30"));
        policy.setOrderLimit(new BigDecimal("80"));
        policy.setDailyBudget(new BigDecimal("100"));
        policy.setMonthlyBudget(new BigDecimal("400"));
        policy.setMaxPriceIncreasePct(15);
        policy.setGroupingMode(GroupingMode.IMMEDIATE);
        policy.setGroupMinItems(3);
        policy.setReviewWindowMinutes(120);
        policy.setPaymentType(PaymentType.WALLET);
        merchants.forEach(merchant -> policy.getAllowedMerchantIds().add(merchant.getId()));
        for (var category : Category.values()) {
            if (category != Category.ALCOHOL) {
                policy.getAllowedCategories().add(category);
            }
        }
        return policy;
    }
}
