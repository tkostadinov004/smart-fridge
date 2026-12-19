package bg.sofia.uni.fmi.smartfridge.model.product;

public enum Category {
    DAIRY("Dairy"),
    EGGS("Eggs"),
    MEAT_FISH("Meat and fish"),
    FRUIT_VEG("Fruit and vegetables"),
    BAKERY("Bread and pastry"),
    PANTRY("Pantry staples"),
    DRINKS("Drinks"),
    SWEETS("Sweets"),
    ALCOHOL("Alcohol"),
    OTHER("Other");

    private final String label;

    Category(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
