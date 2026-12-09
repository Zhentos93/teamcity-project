package teamcity.ui.extensions;

import common.extensions.UserExtension;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import teamcity.api.configs.Config;
import teamcity.api.models.AgentResponse;
import teamcity.api.requests.steps.AgentSteps;
import teamcity.api.requests.steps.UserSteps;

public class ReadyBuildAgentExtension implements ParameterResolver {
    private static final ExtensionContext.Namespace NAMESPACE = ExtensionContext.Namespace.create(ReadyBuildAgentExtension.class);

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == AgentResponse.class;
    }

    @Override
    public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        return context.getStore(NAMESPACE).getOrComputeIfAbsent(AgentResponse.class, key -> {
            String agentName = Config.buildAgentName();
            var specification = new UserSteps().authenticatedSpec(UserExtension.getUser(context));
            return new AgentSteps(specification).findReadyAgents().stream()
                    .filter(agent -> agentName.equals(agent.getName()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "Агент сборки должен быть подключён, авторизован и включён: " + agentName));
        }, AgentResponse.class);
    }
}
