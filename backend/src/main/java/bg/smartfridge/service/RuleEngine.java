package bg.smartfridge.service;

import bg.smartfridge.domain.Allergen;
import bg.smartfridge.domain.AutonomyLevel;
import bg.smartfridge.domain.CheckCode;
import bg.smartfridge.domain.Policy;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Проверява поръчка спрямо границите на домакинството. Връща резултат за всяко правило, не само за нарушените,
 * защото същият списък се показва като обяснение към покупката. Няма достъп до базата.
 */
@Component
public class RuleEngine {

    /** Поръчка над толкова пъти средната се приема за необичайна. */
    private static final BigDecimal UNUSUAL_FACTOR = BigDecimal.valueOf(3);
    private static final int MIN_HISTORY = 3;
    private static final int REPEATED_IN_A_DAY = 2;

    public record Result(CheckCode code, boolean passed, String message) {
    }

    public List<Result> check(OrderFacts order, Policy policy) {
        List<Result> results = new ArrayList<>();
        if (order.automatic() && policy.getAutonomyLevel() != AutonomyLevel.MANUAL) {
            results.add(policy.isMandateActive()
                    ? pass(CheckCode.MANDATE, "Има активно съгласие за автоматични плащания.")
                    : fail(CheckCode.MANDATE, "Няма активно съгласие за автоматични плащания."));
        }
        results.add(policy.getAllowedMerchantIds().contains(order.merchantId())
                ? pass(CheckCode.MERCHANT, order.merchantName() + " е разрешен търговец.")
                : fail(CheckCode.MERCHANT, order.merchantName() + " не е сред разрешените търговци."));

        results.add(lines(order, CheckCode.CATEGORY, line -> !policy.getAllowedCategories().contains(line.category()),
                "Всички категории са разрешени.", line -> "„" + line.product() + "“ е от неразрешена категория ("
                        + line.category().label() + ")."));
        results.add(lines(order, CheckCode.AGE_RESTRICTED, OrderFacts.Line::ageRestricted,
                "Няма продукти с възрастово ограничение.",
                line -> "„" + line.product() + "“ е с възрастово ограничение и не се купува автоматично."));
        if (!policy.getAvoidedAllergens().isEmpty()) {
            results.add(lines(order, CheckCode.ALLERGEN,
                    line -> line.allergens().stream().anyMatch(policy.getAvoidedAllergens()::contains),
                    "Няма алергени, които избягвате.",
                    line -> "„" + line.product() + "“ съдържа " + line.allergens().stream()
                            .filter(policy.getAvoidedAllergens()::contains).map(Allergen::label).sorted()
                            .collect(Collectors.joining(", ")) + "."));
        }
        results.add(lines(order, CheckCode.MAX_PRICE,
                line -> line.maxUnitPrice() != null && line.unitPrice().compareTo(line.maxUnitPrice()) > 0,
                "Цените са под зададените тавани.",
                line -> "„" + line.product() + "“ струва " + perUnit(line.unitPrice(), line.unit()) + " при таван "
                        + perUnit(line.maxUnitPrice(), line.unit()) + "."));
        results.add(lines(order, CheckCode.PRICE_RISE, line -> increasePct(line) > policy.getMaxPriceIncreasePct(),
                "Няма поскъпване над " + policy.getMaxPriceIncreasePct() + "% спрямо последната покупка.",
                line -> "„" + line.product() + "“ е поскъпнал с " + increasePct(line) + "% спрямо последната покупка (допуснато: "
                        + policy.getMaxPriceIncreasePct() + "%)."));

        results.add(limit(CheckCode.ORDER_LIMIT, "Сумата", order.total(), "лимита за поръчка", policy.getOrderLimit()));
        results.add(limit(CheckCode.DAILY_BUDGET, "Похарченото днес с тази поръчка",
                order.spentToday().add(order.total()), "дневния бюджет", policy.getDailyBudget()));
        results.add(limit(CheckCode.MONTHLY_BUDGET, "Похарченото този месец с тази поръчка",
                order.spentThisMonth().add(order.total()), "месечния бюджет", policy.getMonthlyBudget()));
        results.add(anomaly(order));
        return results;
    }

    private Result anomaly(OrderFacts order) {
        for (OrderFacts.Line line : order.lines()) {
            if (line.ordersLastDay() >= REPEATED_IN_A_DAY) {
                return fail(CheckCode.ANOMALY, "„" + line.product() + "“ вече е поръчван " + line.ordersLastDay()
                        + " пъти през последното денонощие.");
            }
        }
        if (order.previousTotals().size() >= MIN_HISTORY) {
            BigDecimal average = order.previousTotals().stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(order.previousTotals().size()), 2, RoundingMode.HALF_UP);
            if (order.total().compareTo(average.multiply(UNUSUAL_FACTOR)) > 0) {
                return fail(CheckCode.ANOMALY, "Сумата е необичайно голяма: средната ви поръчка е " + Texts.money(average) + ".");
            }
        }
        return pass(CheckCode.ANOMALY, "Поръчката не се отличава от обичайните.");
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
        String text = what + " (" + Texts.money(amount) + ") " + (within ? "е в рамките на " : "надвишава ")
                + limitName + " (" + Texts.money(limit) + ").";
        return new Result(code, within, text);
    }

    private static String perUnit(BigDecimal price, String unit) {
        return Texts.money(price) + "/" + unit;
    }

    private static Result pass(CheckCode code, String message) {
        return new Result(code, true, message);
    }

    private static Result fail(CheckCode code, String message) {
        return new Result(code, false, message);
    }
}
