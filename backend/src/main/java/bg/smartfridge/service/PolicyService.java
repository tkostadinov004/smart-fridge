package bg.smartfridge.service;

import bg.smartfridge.domain.AutonomyLevel;
import bg.smartfridge.domain.Category;
import bg.smartfridge.domain.GroupingMode;
import bg.smartfridge.domain.Household;
import bg.smartfridge.domain.Merchant;
import bg.smartfridge.domain.NotificationType;
import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.domain.PaymentType;
import bg.smartfridge.domain.Policy;
import bg.smartfridge.domain.Product;
import bg.smartfridge.domain.PurchaseOrder;
import bg.smartfridge.domain.StockRule;
import bg.smartfridge.repo.MerchantRepository;
import bg.smartfridge.repo.PolicyRepository;
import bg.smartfridge.repo.ProductRepository;
import bg.smartfridge.repo.PurchaseOrderRepository;
import bg.smartfridge.repo.StockRuleRepository;
import bg.smartfridge.security.AuthUser;
import bg.smartfridge.web.Requests;
import bg.smartfridge.web.Views;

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

/** Границите на системата: нива, лимити, съгласие, начин на плащане и минимуми по продукти. */
@Service
@Transactional
public class PolicyService {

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

    public PolicyService(HouseholdGuard guard, PolicyRepository policies, StockRuleRepository rules,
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
    public Views.PolicyView get(Long householdId) {
        Policy policy = find(householdId);
        List<Views.MerchantView> all = merchants.findAll().stream()
                .map(merchant -> new Views.MerchantView(merchant.getId(), merchant.getName(), merchant.getDeliveryFee(),
                        merchant.getFreeDeliveryFrom(), merchant.getMinOrder(), merchant.getDeliveryHours())).toList();
        return new Views.PolicyView(policy.getAutonomyLevel(), policy.getSemiAutoLimit(), policy.getOrderLimit(),
                policy.getDailyBudget(), policy.getMonthlyBudget(), policy.getMaxPriceIncreasePct(),
                policy.getGroupingMode(), policy.getGroupMinItems(), policy.getGroupMinTotal(),
                policy.getReviewWindowMinutes(), policy.isInstantDelivery(), policy.getVacationUntil(),
                policy.isMandateActive(), policy.getMandateGivenAt(), policy.getPaymentType(), policy.getCardLabel(),
                Set.copyOf(policy.getAllowedMerchantIds()), Set.copyOf(policy.getAllowedCategories()),
                Set.copyOf(policy.getAvoidedAllergens()), all);
    }

    public void save(AuthUser user, Requests.SavePolicy request) {
        Policy policy = change(user, request.password());
        Set<Long> known = merchants.findAll().stream().map(Merchant::getId).collect(Collectors.toSet());
        if (!known.containsAll(request.allowedMerchantIds())) {
            throw BusinessException.invalid("Непознат търговец.");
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
        journal.audit(user.householdId(), user.name(), "Променени правила",
                "Преди: " + before + ". Сега: " + describe(policy) + ".", null);
    }

    public void changePayment(AuthUser user, Requests.ChangePayment request) {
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
        journal.audit(user.householdId(), user.name(), "Сменен начин на плащане", switch (request.type()) {
            case WALLET -> "Портфейл";
            case CARD -> policy.getCardLabel();
            case CASH -> "В брой при доставка";
        }, null);
    }

    public void giveMandate(AuthUser user, String password) {
        Policy policy = change(user, password);
        policy.setMandateActive(true);
        policy.setMandateGivenAt(clock.instant());
        journal.audit(user.householdId(), user.name(), "Дадено съгласие",
                "Системата може да плаща сама в границите на правилата: " + describe(policy) + ".", null);
    }

    /** „Спри плащанията“: без парола, за да е възможно с едно натискане. Чакащите поръчки искат одобрение. */
    public void stopPayments(AuthUser user) {
        user.requireOwner();
        guard.lock(user.householdId());
        Policy policy = find(user.householdId());
        policy.setMandateActive(false);
        List<PurchaseOrder> scheduled = orders.findByStatuses(user.householdId(), EnumSet.of(OrderStatus.SCHEDULED));
        for (PurchaseOrder order : scheduled) {
            order.setStatus(OrderStatus.AWAITING_APPROVAL);
            order.setReviewUntil(null);
            order.setDecisionNote("Автоматичните плащания са спрени от " + user.name() + ".");
        }
        journal.audit(user.householdId(), user.name(), "Спрени автоматични плащания",
                "Съгласието е оттеглено. Поръчки, които вече чакат одобрение: " + scheduled.size() + ".", null);
        journal.notify(user.householdId(), NotificationType.PAYMENT, "Автоматичните плащания са спрени",
                "Нищо няма да се плати без ваше одобрение, докато не дадете ново съгласие.", null);
    }

    /** @param until последният ден от отсъствието или null, за да се прекрати */
    public void setVacation(AuthUser user, LocalDate until) {
        user.requireOwner();
        guard.lock(user.householdId());
        if (until != null && until.isBefore(LocalDate.now(clock))) {
            throw BusinessException.invalid("Изберете днешна или бъдеща дата.");
        }
        find(user.householdId()).setVacationUntil(until);
        journal.audit(user.householdId(), user.name(), "Режим „ваканция“",
                until == null ? "Изключен." : "Без автоматични поръчки до " + Texts.date(until) + " включително.", null);
    }

    public void saveRule(AuthUser user, Long productId, Requests.SaveRule request) {
        user.requireOwner();
        guard.lock(user.householdId());
        Product product = products.findVisibleById(user.householdId(), productId)
                .orElseThrow(() -> BusinessException.notFound("Продуктът"));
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
                    throw BusinessException.invalid("Желаното количество трябва да е по-голямо от минимума.");
                }
            }
            case FIXED -> {
                if (automatic && request.refillAmount().signum() == 0) {
                    throw BusinessException.invalid("Въведете колко да се добавя при всяка поръчка.");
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
        journal.audit(user.householdId(), user.name(), "Правило за продукт", "„" + product.getName() + "“: "
                + (automatic ? "поръчва се при " + Texts.quantity(request.minQuantity(), product.getUnit()) + " или по-малко."
                : "не се поръчва автоматично."), null);
    }

    private Policy change(AuthUser user, String password) {
        user.requireOwner();
        passwords.confirm(user, password);
        guard.lock(user.householdId());
        return find(user.householdId());
    }

    private Policy find(Long householdId) {
        return policies.findByHouseholdId(householdId).orElseThrow(() -> BusinessException.notFound("Правилата"));
    }

    private static <T> void replace(Set<T> target, Set<T> values) {
        Set<T> copy = new HashSet<>(values);
        target.retainAll(copy);
        target.addAll(copy);
    }

    private static String describe(Policy policy) {
        return policy.getAutonomyLevel().label() + ", поръчка до " + Texts.money(policy.getOrderLimit()) + ", ден до "
                + Texts.money(policy.getDailyBudget()) + ", месец до " + Texts.money(policy.getMonthlyBudget());
    }

    /** Създава правилата по подразбиране за ново домакинство. */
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
