package teamcity.api.extensions;

import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import teamcity.api.configs.Config;
import teamcity.api.steps.AgentSteps;
import teamcity.api.storage.TestDataStorage;

public class AgentStateExtension implements BeforeEachCallback {

    @Override
    public void beforeEach(ExtensionContext context) {
        AgentSteps agentSteps = new AgentSteps();
        String agentName = Config.agentName();

        boolean initiallyAuthorized = agentSteps.isAuthorized(agentName);
        boolean initiallyEnabled = agentSteps.isEnabled(agentName);

        TestDataStorage.register(
                "Восстановить авторизацию агента " + agentName,
                () -> agentSteps.setAuthorized(agentName, initiallyAuthorized));

        TestDataStorage.register("Восстановить enabled агента " + agentName, () -> {
            // Для изменения enabled агент должен быть авторизован.
            agentSteps.setAuthorized(agentName, true);
            agentSteps.setEnabled(agentName, initiallyEnabled);
        });
    }
}