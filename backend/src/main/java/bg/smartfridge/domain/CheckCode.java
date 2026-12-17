package bg.smartfridge.domain;

/** Правилата, които се проверяват преди всяко плащане. */
public enum CheckCode {
    MANDATE, MERCHANT, CATEGORY, AGE_RESTRICTED, ALLERGEN, MAX_PRICE, PRICE_RISE, ORDER_LIMIT, DAILY_BUDGET, MONTHLY_BUDGET, ANOMALY
}
