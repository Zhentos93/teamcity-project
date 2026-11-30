package teamcity.api.models;

import lombok.Getter;

/**
 * Тип требования к агенту. Остальные значения (exists, contains ...) добавляются по мере появления тестов.
 */
@Getter
public enum AgentRequirementType {
    EQUALS("equals");

    private final String value;

    AgentRequirementType(String value) {
        this.value = value;
    }
}
