package bg.smartfridge;

import bg.smartfridge.domain.AutonomyLevel;
import bg.smartfridge.domain.GroupingMode;
import bg.smartfridge.domain.Offer;
import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.domain.PaymentOperation;
import bg.smartfridge.domain.PaymentType;
import bg.smartfridge.domain.RefillMode;
import bg.smartfridge.domain.Wallet;
import bg.smartfridge.repo.OfferRepository;
import bg.smartfridge.repo.WalletRepository;
import bg.smartfridge.security.AuthUser;
import bg.smartfridge.service.AccountService;
import bg.smartfridge.service.BusinessException;
import bg.smartfridge.service.FridgeService;
import bg.smartfridge.service.FridgeViewService;
import bg.smartfridge.service.OrderExecutor;
import bg.smartfridge.service.OrderFlow;
import bg.smartfridge.service.OrderService;
import bg.smartfridge.service.PaymentService;
import bg.smartfridge.service.PolicyService;
import bg.smartfridge.service.ProductService;
import bg.smartfridge.service.RecipeService;
import bg.smartfridge.service.ReminderService;
import bg.smartfridge.service.ReplenishmentService;
import bg.smartfridge.service.ReportService;
import bg.smartfridge.service.ShoppingService;
import bg.smartfridge.web.Requests;
import bg.smartfridge.web.Views;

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

/** Пътят от последния литър мляко до касовата бележка, върху истински PostgreSQL. */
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
    @Autowired OrderFlow flow;
    @Autowired OrderService orders;
    @Autowired OrderExecutor executor;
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
        add("Прясно мляко", "2");
        policies.saveRule(owner, product("Прясно мляко"), rule("1", RefillMode.UP_TO, "3"));
    }

    @Test
    void droppingToTheMinimumCreatesAnOrderThatExplainsItself() {
        List<Long> created = drink("1");

        Views.OrderView order = order(only(created));
        assertThat(order.summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertThat(order.decisionNote()).contains("Няма активно съгласие");
        assertThat(order.lines()).hasSize(1);
        assertThat(order.lines().get(0).reason()).isEqualTo("Наличност 1 л, минимум 1 л.");
        BigDecimal litres = order.lines().get(0).packSize().multiply(BigDecimal.valueOf(order.lines().get(0).packs()));
        assertThat(litres).isEqualByComparingTo("2");
    }

    @Test
    void stayingAboveTheMinimumOrdersNothing() {
        assertThat(drink("0.5")).isEmpty();
    }

    @Test
    void aMinimumOfZeroNeverOrders() {
        add("Масло", "1");
        policies.saveRule(owner, product("Масло"), rule("0", RefillMode.UP_TO, "2"));
        fridge.consume(owner, product("Масло"), BigDecimal.ONE, false, null);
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
        long id = only(drink("1"));
        Views.OrderView order = order(id);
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
        assertThat(quantity("Прясно мляко")).isEqualByComparingTo("3");
    }

    @Test
    void missingProductsAreNotCharged() {
        add("Яйца", "5");
        policies.saveRule(owner, product("Яйца"), rule("4", RefillMode.FIXED, "10"));
        drink("1");
        fridge.consume(owner, product("Яйца"), BigDecimal.ONE, false, null);
        long id = only(flow.checkStock(owner.householdId()));
        flow.approve(owner, id);
        Views.OrderView order = order(id);
        Views.LineView missing = order.lines().get(0);
        Views.LineView arrived = order.lines().get(1);

        executor.deliver(owner, id, Map.of(missing.id(), 0));

        BigDecimal charged = arrived.packPrice().multiply(BigDecimal.valueOf(arrived.packs())).add(order.deliveryFee());
        assertThat(order(id).summary().chargedTotal()).isEqualByComparingTo(charged);
        assertMoney(new BigDecimal("100").subtract(charged).toPlainString(), "0");
    }

    @Test
    void newLowProductsJoinTheOpenDraftSoOneDeliveryIsPaid() {
        add("Яйца", "5");
        policies.saveRule(owner, product("Яйца"), rule("4", RefillMode.FIXED, "10"));
        long first = only(drink("1"));
        fridge.consume(owner, product("Яйца"), BigDecimal.ONE, false, null);
        long second = only(flow.checkStock(owner.householdId()));

        assertThat(second).isNotEqualTo(first);
        assertThat(orders.list(owner.householdId())).hasSize(1);
        assertThat(order(second).lines()).hasSize(2);
    }

    @Test
    void withConsentTheOrderWaitsForReviewAndThenPaysItself() {
        policies.giveMandate(owner, PASSWORD);
        long id = only(drink("1"));
        Views.OrderView order = order(id);
        assertThat(order.summary().status()).isEqualTo(OrderStatus.SCHEDULED);
        assertThat(order.summary().reviewUntil()).isNotNull();
        assertThat(order.checks()).allMatch(Views.CheckView::passed);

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
        Views.OrderView order = order(only(drink("1")));
        assertThat(order.summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertThat(order.decisionNote()).contains("надвишава лимита за поръчка");
    }

    @Test
    void rulesAreCheckedAgainRightBeforeAnAutomaticPayment() {
        policies.giveMandate(owner, PASSWORD);
        long id = only(drink("1"));
        policies.save(owner, policy(AutonomyLevel.SEMI_AUTO, "30", "1", GroupingMode.IMMEDIATE, 120, false));
        flow.placeScheduled(id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertMoney("100", "0");
    }

    @Test
    void theStopButtonHoldsScheduledOrders() {
        policies.giveMandate(owner, PASSWORD);
        long id = only(drink("1"));
        policies.stopPayments(owner);
        flow.placeScheduled(id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertMoney("100", "0");
    }

    @Test
    void withoutReviewWindowAndWithInstantDeliveryEverythingHappensInOneGo() {
        policies.giveMandate(owner, PASSWORD);
        policies.save(owner, policy(AutonomyLevel.AUTONOMOUS, "0", "80", GroupingMode.IMMEDIATE, 0, true));
        long id = only(drink("1"));
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(quantity("Прясно мляко")).isEqualByComparingTo("3");
    }

    @Test
    void aDeclinedPaymentChangesNeitherStockNorFridgeNorWallet() {
        policies.changePayment(owner, new Requests.ChangePayment(PaymentType.CARD, "declined", PASSWORD));
        long id = only(drink("1"));
        int stock = offerOf(order(id)).getStock();

        flow.approve(owner, id);

        Views.OrderView order = order(id);
        assertThat(order.summary().status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(order.failureNote()).contains("Банката отказа");
        assertThat(offerOf(order).getStock()).isEqualTo(stock);
        assertThat(quantity("Прясно мляко")).isEqualByComparingTo("1");
        assertMoney("100", "0");

        policies.changePayment(owner, new Requests.ChangePayment(PaymentType.WALLET, null, PASSWORD));
        flow.approve(owner, id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void paymentIsRetriedAtMostThreeTimes() {
        policies.changePayment(owner, new Requests.ChangePayment(PaymentType.CARD, "declined", PASSWORD));
        long id = only(drink("1"));
        for (int i = 0; i < 3; i++) {
            flow.approve(owner, id);
        }
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order(id).payments()).hasSize(3).noneMatch(Views.PaymentView::succeeded);
        assertThatThrownBy(() -> flow.approve(owner, id)).isInstanceOf(BusinessException.class);
    }

    @Test
    void anEmptyWalletDeclinesThePayment() {
        AuthUser poor = register(null);
        Long milk = product("Прясно мляко");
        policies.saveRule(poor, milk, rule("1", RefillMode.UP_TO, "3"));
        long id = only(flow.checkStock(poor.householdId()));
        flow.approve(poor, id);
        assertThat(orders.get(poor.householdId(), id).failureNote()).contains("В портфейла има 0,00 €");
    }

    @Test
    void soldOutProductsSendTheOrderBackForEditing() {
        long id = only(drink("1"));
        Views.LineView line = order(id).lines().get(0);
        orders.edit(owner, id, Map.of(line.id(), 900));
        flow.approve(owner, id);
        assertThat(order(id).summary().status()).isEqualTo(OrderStatus.AWAITING_APPROVAL);
        assertThat(order(id).failureNote()).contains("вече няма достатъчно");
        assertMoney("100", "0");
    }

    @Test
    void approvingTwiceAtTheSameMomentChargesOnce() throws Exception {
        long id = only(drink("1"));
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
        long id = only(drink("1"));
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
        long id = only(drink("1"));
        flow.approve(owner, id);
        executor.ship(owner.householdId(), id);
        assertThatThrownBy(() -> executor.cancel(owner, id, 1)).hasMessageContaining("вече е изпратена");
    }

    @Test
    void spoiledProductsAreRefundedOnce() {
        long id = only(drink("1"));
        flow.approve(owner, id);
        executor.deliver(owner, id, Map.of());
        Views.OrderView order = order(id);
        Views.LineView line = order.lines().get(0);

        executor.refund(owner, id, Map.of(line.id(), 1), "Развалено", "r1");
        executor.refund(owner, id, Map.of(line.id(), 1), "Развалено", "r1");

        assertThat(order(id).summary().refundedTotal()).isEqualByComparingTo(line.packPrice());
        assertMoney(new BigDecimal("100").subtract(order.summary().total()).add(line.packPrice()).toPlainString(), "0");
        assertThatThrownBy(() -> executor.refund(owner, id, Map.of(line.id(), 50), "Още", "r2"))
                .hasMessageContaining("най-много");
    }

    @Test
    void groupingWaitsUntilEnoughProductsAreLow() {
        policies.save(owner, policy(AutonomyLevel.SEMI_AUTO, "30", "80", GroupingMode.GROUPED, 120, false));
        add("Яйца", "5");
        policies.saveRule(owner, product("Яйца"), rule("4", RefillMode.FIXED, "10"));
        assertThat(drink("1")).isEmpty();
        fridge.consume(owner, product("Яйца"), BigDecimal.ONE, false, null);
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
        policies.saveRule(owner, product("Прясно мляко"), new Requests.SaveRule(BigDecimal.ONE, RefillMode.UP_TO,
                new BigDecimal("3"), null, Set.of("Горски дол")));
        assertThat(order(only(drink("1"))).lines()).allMatch(line -> line.brand().equals("Горски дол"));
    }

    @Test
    void theShoppingListRespectsTheTotalForTheTrip() {
        drink("0.1");
        shopping.add(owner, product("Сьомга"), new BigDecimal("1"), null);
        shopping.add(owner, product("Хляб"), BigDecimal.ONE, null);
        long id = only(replenishment.orderNow(owner, new BigDecimal("10")));
        assertThat(order(id).summary().total()).isLessThanOrEqualTo(new BigDecimal("10"));
        assertThat(order(id).lines()).extracting(Views.LineView::product).containsExactly("Хляб");
        assertThat(shopping.get(owner.householdId()).items()).hasSize(2);
    }

    @Test
    void aMemberSeesButDoesNotPay() {
        String code = accounts.household(owner).inviteCode();
        AuthUser member = register(code);
        assertThat(member.householdId()).isEqualTo(owner.householdId());
        long id = only(drink("1"));

        assertThatThrownBy(() -> flow.approve(member, id)).hasMessageContaining("Само собственикът");
        assertThatThrownBy(() -> policies.stopPayments(member)).hasMessageContaining("Само собственикът");
        shopping.add(member, product("Шоколад"), BigDecimal.ONE, null);
        assertThat(shopping.get(owner.householdId()).items().get(0).status().name()).isEqualTo("PROPOSED");
        assertThat(accounts.household(member).inviteCode()).isNull();
    }

    @Test
    void anotherHouseholdCannotReachTheOrder() {
        long id = only(drink("1"));
        AuthUser stranger = register(null);
        assertThatThrownBy(() -> orders.get(stranger.householdId(), id)).hasMessageContaining("не съществува");
        assertThatThrownBy(() -> flow.approve(stranger, id)).hasMessageContaining("не съществува");
    }

    @Test
    void changingLimitsNeedsThePassword() {
        assertThatThrownBy(() -> policies.giveMandate(owner, "друга")).hasMessageContaining("Паролата не е вярна");
    }

    @Test
    void cookingTakesAllIngredientsOrNone() {
        Long milk = product("Прясно мляко");
        Long flour = product("Брашно");
        recipes.save(owner, null, new Requests.SaveRecipe("Каша", null, List.of(
                new Requests.Ingredient(milk, new BigDecimal("0.5")), new Requests.Ingredient(flour, new BigDecimal("0.2")))));
        Long recipe = recipes.list(owner.householdId()).get(0).id();

        assertThatThrownBy(() -> recipes.cook(owner, recipe)).hasMessageContaining("не достигат: Брашно");
        assertThat(quantity("Прясно мляко")).isEqualByComparingTo("2");

        recipes.addMissingToList(owner, recipe);
        assertThat(shopping.get(owner.householdId()).items()).hasSize(1);

        add("Брашно", "1");
        recipes.plan(owner, new Requests.Plan(recipe, null, null, LocalDate.now()));
        reminders.remind(owner.householdId());
        recipes.completePlan(owner, recipes.plans(owner.householdId()).get(0).id());
        assertThat(quantity("Прясно мляко")).isEqualByComparingTo("1.5");
        assertThat(recipes.plans(owner.householdId())).isEmpty();

        recipes.save(owner, recipe, new Requests.SaveRecipe("Каша с мляко", "Бърка се.", List.of(
                new Requests.Ingredient(milk, new BigDecimal("0.4")))));
        assertThat(recipes.list(owner.householdId()).get(0).ingredients()).hasSize(1);
        recipes.delete(owner, recipe);
        assertThat(recipes.list(owner.householdId())).isEmpty();
    }

    @Test
    void reportsAndJournalTellTheWholeStory() {
        long id = only(drink("1"));
        flow.approve(owner, id);
        executor.deliver(owner, id, Map.of());
        Views.MoneyView money = reports.money(owner.householdId());
        BigDecimal charged = order(id).summary().chargedTotal();
        assertThat(money.spentThisMonth()).isEqualByComparingTo(charged);
        assertThat(money.byMonth()).hasSize(6);
        assertThat(money.byCategory().stream().map(Views.CategorySpend::amount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(charged);
        assertThat(money.payments()).extracting(Views.PaymentView::operation)
                .containsExactly(PaymentOperation.CAPTURE, PaymentOperation.AUTHORIZE, PaymentOperation.TOP_UP);
        assertThat(reports.audit(owner.householdId())).extracting(Views.AuditView::action)
                .contains("Създадена поръчка", "Одобрено плащане", "Приета доставка");
        reports.markAllRead(owner.householdId());
        assertThat(reports.notifications(owner.householdId())).isNotEmpty().allMatch(Views.NotificationView::read);
    }

    @Test
    void sampleDataGivesAWorkingFridge() {
        String email = UUID.randomUUID() + "@example.com";
        AuthUser user = accounts.register(new Requests.Register("Проба", email, PASSWORD, "Проба", "ул. Тестова 1", null, true));
        assertThat(views.stock(user.householdId())).hasSizeGreaterThan(10);
        assertThat(recipes.list(user.householdId())).hasSize(3);
        assertThat(accounts.login(new Requests.Login(email.toUpperCase(), PASSWORD)).id()).isEqualTo(user.id());
    }

    private AuthUser register(String inviteCode) {
        return accounts.register(new Requests.Register("Ана", UUID.randomUUID() + "@example.com", PASSWORD,
                "Тест", "ул. Тестова 1", inviteCode, false));
    }

    private Long product(String name) {
        return products.list(owner.householdId()).stream().filter(product -> product.name().equals(name))
                .findFirst().orElseThrow().id();
    }

    private void add(String name, String quantity) {
        fridge.add(owner, product(name), new BigDecimal(quantity), null, null);
    }

    private List<Long> drink(String litres) {
        fridge.consume(owner, product("Прясно мляко"), new BigDecimal(litres), false, null);
        return flow.checkStock(owner.householdId());
    }

    private Views.OrderView order(long id) {
        return orders.get(owner.householdId(), id);
    }

    private Offer offerOf(Views.OrderView order) {
        Views.LineView line = order.lines().get(0);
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

    private static long only(List<Long> ids) {
        assertThat(ids).hasSize(1);
        return ids.get(0);
    }

    private static Requests.SaveRule rule(String min, RefillMode mode, String amount) {
        return new Requests.SaveRule(new BigDecimal(min), mode, new BigDecimal(amount), null, Set.of());
    }

    private Requests.SavePolicy policy(AutonomyLevel level, String semiLimit, String orderLimit, GroupingMode grouping,
                                       int reviewMinutes, boolean instant) {
        Views.PolicyView current = policies.get(owner.householdId());
        return new Requests.SavePolicy(level, new BigDecimal(semiLimit), new BigDecimal(orderLimit), new BigDecimal("100"),
                new BigDecimal("400"), 15, grouping, 2, null, reviewMinutes, instant, current.allowedMerchantIds(),
                current.allowedCategories(), Set.of(), PASSWORD);
    }
}
