package bg.smartfridge.domain;

/** Колко свобода има системата да плаща сама. */
public enum AutonomyLevel {
    MANUAL("Ръчно"),
    SEMI_AUTO("Полуавтоматично"),
    AUTONOMOUS("Автономно");

    private final String label;

    AutonomyLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
