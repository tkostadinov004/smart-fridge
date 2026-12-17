package bg.smartfridge.domain;

/** Алерген, който домакинството може да избягва. */
public enum Allergen {
    GLUTEN("глутен"),
    MILK("мляко"),
    EGGS("яйца"),
    NUTS("ядки"),
    FISH("риба"),
    SOY("соя");

    private final String label;

    Allergen(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
