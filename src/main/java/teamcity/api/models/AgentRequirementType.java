package teamcity.api.models;

/** Тип требования к агенту. Остальные значения (exists, contains ...) добавляются по мере появления тестов. */
public enum AgentRequirementType {
    EQUALS("equals");

    private final String value;

    AgentRequirementType(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}
