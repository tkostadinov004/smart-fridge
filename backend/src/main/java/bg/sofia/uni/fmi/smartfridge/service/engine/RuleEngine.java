package bg.sofia.uni.fmi.smartfridge.service.engine;

import bg.sofia.uni.fmi.smartfridge.model.order.CheckCode;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Checks an order against the rules of the household.
 *
 * <p>The engine has no state and does not access the database: everything it needs is passed as
 * {@link OrderFacts} and {@link Policy}.</p>
 */
@Component
public class RuleEngine {

    private static final BigDecimal UNUSUAL_FACTOR = BigDecimal.valueOf(3);
    private static final int MIN_HISTORY = 3;
    private static final int REPEATED_IN_A_DAY = 2;

    /**
     * The result of one rule check.
     *
     * @param code    the {@link CheckCode} of the rule
     * @param passed  whether the order satisfies the rule
     * @param message an explanation of the result
     */
    public record Result(CheckCode code, boolean passed, String message) {
    }

    /**
     * Runs every rule check on an order.
     *
     * <p>The consent check runs only for automatic orders when the autonomy level is not manual. The allergen check
     * runs only when the household avoids some allergens. Every other check always runs. Limits are inclusive.</p>
     *
     * @param order  the {@link OrderFacts} of the order
     * @param policy the policy of the household
     * @return a list of {@link Result}, one per check that ran
     */
    public List<Result> check(OrderFacts order, Policy policy) {
        List<Result> results = new ArrayList<>();
        if (order.automatic() && policy.getAutonomyLevel() != AutonomyLevel.MANUAL) {
            results.add(policy.isMandateActive()
                    ? pass(CheckCode.MANDATE, "There is active consent for automatic payments.")
                    : fail(CheckCode.MANDATE, "There is no active consent for automatic payments."));
        }
        results.add(policy.getAllowedMerchantIds().contains(order.merchantId())
                ? pass(CheckCode.MERCHANT, order.merchantName() + " is an allowed merchant.")
                : fail(CheckCode.MERCHANT, order.merchantName() + " is not among the allowed merchants."));

        results.add(lines(order, CheckCode.CATEGORY, line -> !policy.getAllowedCategories().contains(line.category()),
                "All categories are allowed.", line -> "\"" + line.product() + "\" is in a category that is not allowed ("
                        + line.category().label() + ")."));
        results.add(lines(order, CheckCode.AGE_RESTRICTED, OrderFacts.Line::ageRestricted,
                "No age-restricted products.",
                line -> "\"" + line.product() + "\" is age-restricted and is not bought automatically."));
        if (!policy.getAvoidedAllergens().isEmpty()) {
            results.add(lines(order, CheckCode.ALLERGEN,
                    line -> line.allergens().stream().anyMatch(policy.getAvoidedAllergens()::contains),
                    "No allergens you avoid.",
                    line -> "\"" + line.product() + "\" contains " + line.allergens().stream()
                            .filter(policy.getAvoidedAllergens()::contains).map(Allergen::label).sorted()
                            .collect(Collectors.joining(", ")) + "."));
        }
        results.add(lines(order, CheckCode.MAX_PRICE,
                line -> line.maxUnitPrice() != null && line.unitPrice().compareTo(line.maxUnitPrice()) > 0,
                "Prices are below the set caps.",
                line -> "\"" + line.product() + "\" costs " + perUnit(line.unitPrice(), line.unit()) + " with a cap of "
                        + perUnit(line.maxUnitPrice(), line.unit()) + "."));
        results.add(lines(order, CheckCode.PRICE_RISE, line -> increasePct(line) > policy.getMaxPriceIncreasePct(),
                "No price increase over " + policy.getMaxPriceIncreasePct() + "% compared to the last purchase.",
                line -> "\"" + line.product() + "\" went up by " + increasePct(line) + "% compared to the last purchase (allowed: "
                        + policy.getMaxPriceIncreasePct() + "%)."));

        results.add(limit(CheckCode.ORDER_LIMIT, "The total", order.total(), "the order limit", policy.getOrderLimit()));
        results.add(limit(CheckCode.DAILY_BUDGET, "Spending today including this order",
                order.spentToday().add(order.total()), "the daily budget", policy.getDailyBudget()));
        results.add(limit(CheckCode.MONTHLY_BUDGET, "Spending this month including this order",
                order.spentThisMonth().add(order.total()), "the monthly budget", policy.getMonthlyBudget()));
        results.add(anomaly(order));
        return results;
    }

    private Result anomaly(OrderFacts order) {
        for (OrderFacts.Line line : order.lines()) {
            if (line.ordersLastDay() >= REPEATED_IN_A_DAY) {
                return fail(CheckCode.ANOMALY, "\"" + line.product() + "\" has already been ordered " + line.ordersLastDay()
                        + " times in the last 24 hours.");
            }
        }
        if (order.previousTotals().size() >= MIN_HISTORY) {
            BigDecimal average = order.previousTotals().stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(order.previousTotals().size()), 2, RoundingMode.HALF_UP);
            if (order.total().compareTo(average.multiply(UNUSUAL_FACTOR)) > 0) {
                return fail(CheckCode.ANOMALY, "The total is unusually large: your average order is " + TextUtils.money(average) + ".");
            }
        }
        return pass(CheckCode.ANOMALY, "The order is in line with your usual orders.");
    }

    private static int increasePct(OrderFacts.Line line) {
        if (line.lastUnitPrice() == null || line.lastUnitPrice().signum() == 0) {
            return 0;
        }
        return line.unitPrice().subtract(line.lastUnitPrice()).multiply(BigDecimal.valueOf(100))
                .divide(line.lastUnitPrice(), 0, RoundingMode.CEILING).intValue();
    }

    private static Result lines(OrderFacts order, CheckCode code, Predicate<OrderFacts.Line> violates, String passed,
                                Function<OrderFacts.Line, String> describe) {
        String problems = order.lines().stream().filter(violates).map(describe).collect(Collectors.joining(" "));
        return problems.isEmpty() ? pass(code, passed) : fail(code, problems);
    }

    private static Result limit(CheckCode code, String what, BigDecimal amount, String limitName, BigDecimal limit) {
        boolean within = amount.compareTo(limit) <= 0;
        String text = what + " (" + TextUtils.money(amount) + ") " + (within ? "is within " : "exceeds ")
                + limitName + " (" + TextUtils.money(limit) + ").";
        return new Result(code, within, text);
    }

    private static String perUnit(BigDecimal price, String unit) {
        return TextUtils.money(price) + "/" + unit;
    }

    private static Result pass(CheckCode code, String message) {
        return new Result(code, true, message);
    }

    private static Result fail(CheckCode code, String message) {
        return new Result(code, false, message);
    }
}
