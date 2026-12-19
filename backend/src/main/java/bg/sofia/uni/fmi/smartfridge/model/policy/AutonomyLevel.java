package bg.sofia.uni.fmi.smartfridge.model.policy;

public enum AutonomyLevel {
    MANUAL("Manual"),
    SEMI_AUTO("Semi-automatic"),
    AUTONOMOUS("Autonomous");

    private final String label;

    AutonomyLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
