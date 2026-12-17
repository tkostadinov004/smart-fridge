package bg.smartfridge.domain;

/** Категория продукти. */
public enum Category {
    DAIRY("Млечни"),
    EGGS("Яйца"),
    MEAT_FISH("Месо и риба"),
    FRUIT_VEG("Плодове и зеленчуци"),
    BAKERY("Хляб и тестени"),
    PANTRY("Основни продукти"),
    DRINKS("Напитки"),
    SWEETS("Сладки"),
    ALCOHOL("Алкохол"),
    OTHER("Други");

    private final String label;

    Category(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
