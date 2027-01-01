package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserLoginDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserRegisterDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.ChangePaymentDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SavePolicyDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SaveStockRuleDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.CreatePlanDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.IngredientDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.recipe.SaveRecipeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.AuditEntryDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.NotificationDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderCheckDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderLineDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.CategorySpendDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.MoneyOverviewDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.PaymentDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.policy.PolicyDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.order.InvalidOrderStateException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentOperation;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.payment.Wallet;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.GroupingMode;
import bg.sofia.uni.fmi.smartfridge.repository.OfferRepository;
import bg.sofia.uni.fmi.smartfridge.repository.WalletRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.AccountService;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeViewService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PaymentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PolicyService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ProductService;
import bg.sofia.uni.fmi.smartfridge.service.contract.RecipeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReminderService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReportService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ShoppingService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class OrderFlowTest {

    private static final String PASSWORD = "parola-123";

    @Autowired AccountService accounts;
    @Autowired FridgeService fridge;
    @Autowired FridgeViewService views;
    @Autowired ProductService products;
    @Autowired PolicyService policies;
    @Autowired PaymentService payments;
    @Autowired ReplenishmentService replenishment;
    @Autowired OrderFlowService flow;
    @Autowired OrderService orders;
    @Autowired OrderExecutionService executor;
    @Autowired ShoppingService shopping;
    @Autowired RecipeService recipes;
    @Autowired ReportService reports;
    @Autowired ReminderService reminders;
    @Autowired OfferRepository offers;
    @Autowired WalletRepository wallets;

    private AuthUser owner;

    @BeforeEach
    void newHousehold() {
        owner = register(null);
        payments.topUp(owner, new BigDecimal("100"), "start");
        add("Fresh milk", "2");
        policies.saveRule(owner, product("Fresh milk"), rule("1", RefillMode.UP_TO, "3"));
    }

    @Test
    void droppingToTheMinimumCreatesAnOrderThatExplainsItself() {
        List<UUID> created = drink("1");

        OrderDetailsDTO order = order(only(created));
        assertThat(order.summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertThat(order.summary().createdBy()).isNull();
        assertThat(order.decisionNote()).contains("There is no active consent");
        assertThat(order.lines()).hasSize(1);
        assertThat(order.lines().get(0).reason()).isEqualTo("Stock 1 l, minimum 1 l.");
        BigDecimal litres = order.lines().get(0).packSize().multiply(BigDecimal.valueOf(order.lines().get(0).packs()));
        assertThat(litres).isEqualByComparingTo("2");
    }

    @Test
    void stayingAboveTheMinimumOrdersNothing() {
        assertThat(drink("0.5")).isEmpty();
    }

    @Test
    void aMinimumOfZeroNeverOrders() {
        add("Butter", "1");
        policies.saveRule(owner, product("Butter"), rule("0", RefillMode.UP_TO, "2"));
        fridge.consume(owner, product("Butter"), BigDecimal.ONE, false, null);
        assertThat(flow.checkStock(owner.householdId())).isEmpty();
    }

    @Test
    void aSecondCheckDoesNotOrderTheSameProductAgain() {
        drink("1");
        assertThat(drink("0.5")).isEmpty();
        assertThat(orders.list(owner.householdId())).hasSize(1);
    }

    @Test
    void approvalHoldsTheMoneyAndDeliveryChargesOnlyWhatArrived() {
        UUID id = only(drink("1"));
        OrderDetailsDTO order = order(id);
        BigDecimal total = order.summary().total();
        int stockBefore = offerOf(order).getStock();

        flow.approve(owner, id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.PAID);
        assertMoney("100", total.toPlainString());
        assertThat(offerOf(order).getStock()).isEqualTo(stockBefore - order.lines().get(0).packs());

        executor.ship(owner.householdId(), id);
        executor.deliver(owner, id, Map.of());
        order = order(id);
        assertThat(order.summary().status()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.receiptNumber()).startsWith("SF-");
        assertMoney(new BigDecimal("100").subtract(total).toPlainString(), "0");
        assertThat(quantity("Fresh milk")).isEqualByComparingTo("3");
    }

    @Test
    void missingProductsAreNotCharged() {
        add("Eggs", "5");
        policies.saveRule(owner, product("Eggs"), rule("4", RefillMode.FIXED, "10"));
        drink("1");
        fridge.consume(owner, product("Eggs"), BigDecimal.ONE, false, null);
        UUID id = only(flow.checkStock(owner.householdId()));
        flow.approve(owner, id);
        OrderDetailsDTO order = order(id);
        OrderLineDTO missing = order.lines().get(0);
        OrderLineDTO arrived = order.lines().get(1);

        executor.deliver(owner, id, Map.of(missing.id(), 0));

        BigDecimal charged = arrived.packPrice().multiply(BigDecimal.valueOf(arrived.packs())).add(order.deliveryFee());
        assertThat(order(id).summary().chargedTotal()).isEqualByComparingTo(charged);
        assertMoney(new BigDecimal("100").subtract(charged).toPlainString(), "0");
    }

    @Test
    void newLowProductsJoinTheOpenDraftSoOneDeliveryIsPaid() {
        add("Eggs", "5");
        policies.saveRule(owner, product("Eggs"), rule("4", RefillMode.FIXED, "10"));
        UUID first = only(drink("1"));
        fridge.consume(owner, product("Eggs"), BigDecimal.ONE, false, null);
        UUID second = only(flow.checkStock(owner.householdId()));

        assertThat(second).isNotEqualTo(first);
        assertThat(orders.list(owner.householdId())).hasSize(1);
        assertThat(order(second).lines()).hasSize(2);
    }

    @Test
    void withConsentTheOrderWaitsForReviewAndThenPaysItself() {
        policies.giveMandate(owner, PASSWORD);
        UUID id = only(drink("1"));
        OrderDetailsDTO order = order(id);
        assertThat(order.summary().status()).isEqualTo(OrderStatus.SCHEDULED);
        assertThat(order.summary().reviewUntil()).isNotNull();
        assertThat(order.checks()).allMatch(OrderCheckDTO::passed);

        flow.placeScheduled(id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.PAID);
        assertThat(order(id).approvedBy()).isNull();
    }

    @Test
    void semiAutoSendsLargerOrdersForApproval() {
        policies.giveMandate(owner, PASSWORD);
        policies.save(owner, policy(AutonomyLevel.SEMI_AUTO, "1", "80", GroupingMode.IMMEDIATE, 120, false));
        assertThat(order(only(drink("1"))).summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
    }

    @Test
    void anOrderOverTheLimitWaitsEvenWhenFullyAutonomous() {
        policies.giveMandate(owner, PASSWORD);
        policies.save(owner, policy(AutonomyLevel.AUTONOMOUS, "0", "1", GroupingMode.IMMEDIATE, 0, false));
        OrderDetailsDTO order = order(only(drink("1")));
        assertThat(order.summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertThat(order.decisionNote()).contains("exceeds the order limit");
    }

    @Test
    void rulesAreCheckedAgainRightBeforeAnAutomaticPayment() {
        policies.giveMandate(owner, PASSWORD);
        UUID id = only(drink("1"));
        policies.save(owner, policy(AutonomyLevel.SEMI_AUTO, "30", "1", GroupingMode.IMMEDIATE, 120, false));
        flow.placeScheduled(id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertMoney("100", "0");
    }

    @Test
    void theStopButtonHoldsScheduledOrders() {
        policies.giveMandate(owner, PASSWORD);
        UUID id = only(drink("1"));
        policies.stopPayments(owner);
        flow.placeScheduled(id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertMoney("100", "0");
    }

    @Test
    void withoutReviewWindowAndWithInstantDeliveryEverythingHappensInOneGo() {
        policies.giveMandate(owner, PASSWORD);
        policies.save(owner, policy(AutonomyLevel.AUTONOMOUS, "0", "80", GroupingMode.IMMEDIATE, 0, true));
        UUID id = only(drink("1"));
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(quantity("Fresh milk")).isEqualByComparingTo("3");
    }

    @Test
    void aDeclinedPaymentChangesNeitherStockNorFridgeNorWallet() {
        policies.changePayment(owner, new ChangePaymentDTO(PaymentType.CARD, "declined", PASSWORD));
        UUID id = only(drink("1"));
        int stock = offerOf(order(id)).getStock();

        flow.approve(owner, id);

        OrderDetailsDTO order = order(id);
        assertThat(order.summary().status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(order.failureNote()).contains("The bank declined");
        assertThat(offerOf(order).getStock()).isEqualTo(stock);
        assertThat(quantity("Fresh milk")).isEqualByComparingTo("1");
        assertMoney("100", "0");

        policies.changePayment(owner, new ChangePaymentDTO(PaymentType.WALLET, null, PASSWORD));
        flow.approve(owner, id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void paymentIsRetriedAtMostThreeTimes() {
        policies.changePayment(owner, new ChangePaymentDTO(PaymentType.CARD, "declined", PASSWORD));
        UUID id = only(drink("1"));
        for (int i = 0; i < 3; i++) {
            flow.approve(owner, id);
        }
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order(id).payments()).hasSize(3).noneMatch(PaymentDetailsDTO::succeeded);
        assertThatThrownBy(() -> flow.approve(owner, id)).isInstanceOf(InvalidOrderStateException.class);
    }

    @Test
    void anEmptyWalletDeclinesThePayment() {
        AuthUser poor = register(null);
        UUID milk = product("Fresh milk");
        policies.saveRule(poor, milk, rule("1", RefillMode.UP_TO, "3"));
        UUID id = only(flow.checkStock(poor.householdId()));
        flow.approve(poor, id);
        assertThat(orders.get(poor.householdId(), id).failureNote()).contains("The wallet has 0,00 €");
    }

    @Test
    void soldOutProductsSendTheOrderBackForEditing() {
        UUID id = only(drink("1"));
        OrderLineDTO line = order(id).lines().get(0);
        orders.edit(owner, id, Map.of(line.id(), 900));
        flow.approve(owner, id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertThat(order(id).failureNote()).contains("no longer has enough");
        assertMoney("100", "0");
    }

    @Test
    void approvingTwiceAtTheSameMomentChargesOnce() throws Exception {
        UUID id = only(drink("1"));
        BigDecimal total = order(id).summary().total();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        Callable<Void> approve = () -> {
            flow.approve(owner, id);
            return null;
        };
        for (var result : pool.invokeAll(List.of(approve, approve, approve, approve, approve, approve))) {
            result.get();
        }
        pool.shutdown();
        assertMoney("100", total.toPlainString());
        assertThat(order(id).payments()).hasSize(1);
    }

    @Test
    void topUpWithTheSameRequestCountsOnce() {
        payments.topUp(owner, new BigDecimal("20"), "same");
        payments.topUp(owner, new BigDecimal("20"), "same");
        assertMoney("120", "0");
    }

    @Test
    void cancellingAPaidOrderReleasesTheMoneyAndPausesTheProduct() {
        UUID id = only(drink("1"));
        int stock = offerOf(order(id)).getStock();
        flow.approve(owner, id);
        executor.cancel(owner, id, 2);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(offerOf(order(id)).getStock()).isEqualTo(stock);
        assertMoney("100", "0");
        assertThat(drink("0.5")).isEmpty();
    }

    @Test
    void aShippedOrderCannotBeCancelled() {
        UUID id = only(drink("1"));
        flow.approve(owner, id);
        executor.ship(owner.householdId(), id);
        assertThatThrownBy(() -> executor.cancel(owner, id, 1)).hasMessageContaining("has already been sent");
    }

    @Test
    void spoiledProductsAreRefundedOnce() {
        UUID id = only(drink("1"));
        flow.approve(owner, id);
        executor.deliver(owner, id, Map.of());
        OrderDetailsDTO order = order(id);
        OrderLineDTO line = order.lines().get(0);

        executor.refund(owner, id, Map.of(line.id(), 1), "Spoiled", "r1");
        executor.refund(owner, id, Map.of(line.id(), 1), "Spoiled", "r1");

        assertThat(order(id).summary().refundedTotal()).isEqualByComparingTo(line.packPrice());
        assertMoney(new BigDecimal("100").subtract(order.summary().total()).add(line.packPrice()).toPlainString(), "0");
        assertThatThrownBy(() -> executor.refund(owner, id, Map.of(line.id(), 50), "More", "r2"))
                .hasMessageContaining("at most");
    }

    @Test
    void groupingWaitsUntilEnoughProductsAreLow() {
        policies.save(owner, policy(AutonomyLevel.SEMI_AUTO, "30", "80", GroupingMode.GROUPED, 120, false));
        add("Eggs", "5");
        policies.saveRule(owner, product("Eggs"), rule("4", RefillMode.FIXED, "10"));
        assertThat(drink("1")).isEmpty();
        fridge.consume(owner, product("Eggs"), BigDecimal.ONE, false, null);
        assertThat(order(only(flow.checkStock(owner.householdId()))).lines()).hasSize(2);
    }

    @Test
    void vacationPausesOrdering() {
        policies.setVacation(owner, LocalDate.now().plusDays(5));
        assertThat(drink("1")).isEmpty();
        policies.setVacation(owner, null);
        assertThat(flow.checkStock(owner.householdId())).hasSize(1);
    }

    @Test
    void onlyAcceptedBrandsAreOrdered() {
        policies.saveRule(owner, product("Fresh milk"), new SaveStockRuleDTO(BigDecimal.ONE, RefillMode.UP_TO,
                new BigDecimal("3"), null, Set.of("Forest Dale")));
        assertThat(order(only(drink("1"))).lines()).allMatch(line -> line.brand().equals("Forest Dale"));
    }

    @Test
    void theShoppingListRespectsTheTotalForTheTrip() {
        drink("0.1");
        shopping.add(owner, product("Salmon"), new BigDecimal("1"), null);
        shopping.add(owner, product("Bread"), BigDecimal.ONE, null);
        UUID id = only(replenishment.orderNow(owner, new BigDecimal("10"), null));
        assertThat(order(id).summary().total()).isLessThanOrEqualTo(new BigDecimal("10"));
        assertThat(order(id).lines()).extracting(OrderLineDTO::product).containsExactly("Bread");
        assertThat(shopping.get(owner).items()).hasSize(2);
    }

    @Test
    void theShopIsChosenByTheAppOrByThePerson() {
        shopping.add(owner, product("Bread"), new BigDecimal("30"), null);
        var list = shopping.get(owner);
        var orderable = list.quotes().stream().filter(quote -> quote.found() > 0 && !quote.belowMinimum()).toList();
        assertThat(orderable).hasSizeGreaterThan(1);
        assertThat(list.recommendation()).startsWith(orderable.get(0).merchant());

        UUID automatic = only(replenishment.orderNow(owner, null, null));
        assertThat(order(automatic).summary().merchant()).isEqualTo(orderable.get(0).merchant());
        assertThat(order(automatic).decisionNote()).endsWith(list.recommendation());
        executor.cancel(owner, automatic, 1);

        var other = orderable.get(orderable.size() - 1);
        UUID manual = only(replenishment.orderNow(owner, null, other.merchantId()));
        assertThat(order(manual).summary().merchant()).isEqualTo(other.merchant());
    }

    @Test
    void aMemberSeesButDoesNotPay() {
        String code = accounts.household(owner).inviteCode();
        AuthUser member = register(code);
        assertThat(member.householdId()).isEqualTo(owner.householdId());
        UUID id = only(drink("1"));

        assertThatThrownBy(() -> flow.approve(member, id)).hasMessageContaining("Only the household owner");
        assertThatThrownBy(() -> policies.stopPayments(member)).hasMessageContaining("Only the household owner");
        shopping.add(member, product("Chocolate"), BigDecimal.ONE, null);
        assertThat(shopping.get(owner).items().get(0).status().name()).isEqualTo("PROPOSED");
        assertThat(accounts.household(member).inviteCode()).isNull();
    }

    @Test
    void aMemberOrderWaitsForTheOwnerAndRejectingItDoesNotAcceptTheSuggestion() {
        AuthUser member = register(accounts.household(owner).inviteCode());
        shopping.add(member, product("Bread"), BigDecimal.ONE, null);

        UUID id = only(replenishment.orderNow(member, null, null));

        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertThat(order(id).summary().createdBy()).isEqualTo(member.name());
        assertThatThrownBy(() -> flow.approve(member, id)).hasMessageContaining("Only the household owner");
        executor.cancel(owner, id, 1);
        assertThat(shopping.get(owner).items().get(0).status().name()).isEqualTo("PROPOSED");
    }

    @Test
    void anotherHouseholdCannotReachTheOrder() {
        UUID id = only(drink("1"));
        AuthUser stranger = register(null);
        assertThatThrownBy(() -> orders.get(stranger.householdId(), id)).hasMessageContaining("does not exist");
        assertThatThrownBy(() -> flow.approve(stranger, id)).hasMessageContaining("does not exist");
    }

    @Test
    void changingLimitsNeedsThePassword() {
        assertThatThrownBy(() -> policies.giveMandate(owner, "wrong-password")).hasMessageContaining("Incorrect password");
    }

    @Test
    void cookingTakesAllIngredientsOrNone() {
        UUID milk = product("Fresh milk");
        UUID flour = product("Flour");
        recipes.save(owner, null, new SaveRecipeDTO("Porridge", null, List.of(
                new IngredientDTO(milk, new BigDecimal("0.5")), new IngredientDTO(flour, new BigDecimal("0.2")))));
        UUID recipe = recipes.list(owner.householdId()).get(0).id();

        assertThatThrownBy(() -> recipes.cook(owner, recipe)).hasMessageContaining("the following are missing: Flour");
        assertThat(quantity("Fresh milk")).isEqualByComparingTo("2");

        recipes.addMissingToList(owner, recipe);
        assertThat(shopping.get(owner).items()).hasSize(1);

        add("Flour", "1");
        recipes.plan(owner, new CreatePlanDTO(recipe, null, null, LocalDate.now()));
        reminders.remind(owner.householdId());
        recipes.completePlan(owner, recipes.plans(owner.householdId()).get(0).id());
        assertThat(quantity("Fresh milk")).isEqualByComparingTo("1.5");
        assertThat(recipes.plans(owner.householdId())).isEmpty();

        recipes.save(owner, recipe, new SaveRecipeDTO("Porridge with milk", "Stir.", List.of(
                new IngredientDTO(milk, new BigDecimal("0.4")))));
        assertThat(recipes.list(owner.householdId()).get(0).ingredients()).hasSize(1);
        recipes.delete(owner, recipe);
        assertThat(recipes.list(owner.householdId())).isEmpty();
    }

    @Test
    void reportsAndJournalTellTheWholeStory() {
        UUID id = only(drink("1"));
        flow.approve(owner, id);
        executor.deliver(owner, id, Map.of());
        MoneyOverviewDTO money = reports.money(owner.householdId());
        BigDecimal charged = order(id).summary().chargedTotal();
        assertThat(money.spentThisMonth()).isEqualByComparingTo(charged);
        assertThat(money.byMonth()).hasSize(6);
        assertThat(money.byCategory().stream().map(CategorySpendDTO::amount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(charged);
        assertThat(money.payments()).extracting(PaymentDetailsDTO::operation)
                .containsExactly(PaymentOperation.CAPTURE, PaymentOperation.AUTHORIZE, PaymentOperation.TOP_UP);
        assertThat(reports.audit(owner.householdId())).extracting(AuditEntryDTO::action)
                .contains("Order created", "Approved payment", "Delivery received");
        reports.markAllRead(owner.householdId());
        assertThat(reports.notifications(owner.householdId())).isNotEmpty().allMatch(NotificationDTO::read);
    }

    @Test
    void aRemovedReminderDoesNotComeBack() {
        fridge.add(owner, product("Butter"), BigDecimal.ONE, null, LocalDate.now());
        reminders.remind(owner.householdId());
        List<NotificationDTO> before = reports.notifications(owner.householdId());
        NotificationDTO reminder = before.stream().filter(item -> item.title().contains("Butter")).findFirst().orElseThrow();

        reports.markRead(owner.householdId(), reminder.id());
        assertThat(reports.notifications(owner.householdId())).filteredOn(item -> item.id().equals(reminder.id()))
                .allMatch(NotificationDTO::read);
        reports.dismiss(owner.householdId(), reminder.id());
        reminders.remind(owner.householdId());

        assertThat(reports.notifications(owner.householdId())).hasSize(before.size() - 1)
                .noneMatch(item -> item.title().contains("Butter"));
        UUID stranger = register(null).householdId();
        assertThatThrownBy(() -> reports.dismiss(stranger, reminder.id())).hasMessageContaining("does not exist");
    }

    @Test
    void sampleDataGivesAWorkingFridge() {
        String email = UUID.randomUUID() + "@example.com";
        AuthUser user = accounts.register(new UserRegisterDTO("Test", email, PASSWORD, "Test", "1 Test St.", null, true));
        assertThat(views.stock(user.householdId())).hasSizeGreaterThan(10);
        assertThat(recipes.list(user.householdId())).hasSize(3);
        assertThat(accounts.login(new UserLoginDTO(email.toUpperCase(), PASSWORD)).id()).isEqualTo(user.id());
    }

    private AuthUser register(String inviteCode) {
        return accounts.register(new UserRegisterDTO("Ana", UUID.randomUUID() + "@example.com", PASSWORD,
                "Test", "1 Test St.", inviteCode, false));
    }

    private UUID product(String name) {
        return products.list(owner.householdId()).stream().filter(product -> product.name().equals(name))
                .findFirst().orElseThrow().id();
    }

    private void add(String name, String quantity) {
        fridge.add(owner, product(name), new BigDecimal(quantity), null, null);
    }

    private List<UUID> drink(String litres) {
        fridge.consume(owner, product("Fresh milk"), new BigDecimal(litres), false, null);
        return flow.checkStock(owner.householdId());
    }

    private OrderDetailsDTO order(UUID id) {
        return orders.get(owner.householdId(), id);
    }

    private Offer offerOf(OrderDetailsDTO order) {
        OrderLineDTO line = order.lines().get(0);
        return offers.findForProducts(List.of(line.productId())).stream()
                .filter(offer -> offer.getMerchant().getName().equals(order.summary().merchant())
                        && offer.getBrand().equals(line.brand()) && offer.getPackSize().compareTo(line.packSize()) == 0)
                .findFirst().orElseThrow();
    }

    private BigDecimal quantity(String name) {
        return views.stock(owner.householdId()).stream().filter(item -> item.name().equals(name))
                .findFirst().orElseThrow().quantity();
    }

    private void assertMoney(String balance, String held) {
        Wallet wallet = wallets.findByHouseholdId(owner.householdId()).orElseThrow();
        assertThat(wallet.getBalance()).isEqualByComparingTo(balance);
        assertThat(wallet.getHeld()).isEqualByComparingTo(held);
    }

    private static UUID only(List<UUID> ids) {
        assertThat(ids).hasSize(1);
        return ids.get(0);
    }

    private static SaveStockRuleDTO rule(String min, RefillMode mode, String amount) {
        return new SaveStockRuleDTO(new BigDecimal(min), mode, new BigDecimal(amount), null, Set.of());
    }

    private SavePolicyDTO policy(AutonomyLevel level, String semiLimit, String orderLimit, GroupingMode grouping,
                                       int reviewMinutes, boolean instant) {
        PolicyDetailsDTO current = policies.get(owner.householdId());
        return new SavePolicyDTO(level, new BigDecimal(semiLimit), new BigDecimal(orderLimit), new BigDecimal("100"),
                new BigDecimal("400"), 15, grouping, 2, null, reviewMinutes, instant, current.allowedMerchantIds(),
                current.allowedCategories(), Set.of(), PASSWORD);
    }
}
