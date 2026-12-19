package bg.sofia.uni.fmi.smartfridge.model.product;

public enum Allergen {
    GLUTEN("gluten"),
    MILK("milk"),
    EGGS("eggs"),
    NUTS("nuts"),
    FISH("fish"),
    SOY("soy");

    private final String label;

    Allergen(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
