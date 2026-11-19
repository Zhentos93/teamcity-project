package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.configs.Config;
import teamcity.api.models.AgentListResponse;
import teamcity.api.models.AgentResponse;
import teamcity.api.models.AgentStatus;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.List;
import java.util.Map;

public class AgentSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AgentSteps.class);

    // Выделенный агент для тестов сборок; имя настраивается в config.properties.
    public static final String BUILD_AGENT_NAME = Config.buildAgentName();
    private static final int CONNECT_TIMEOUT_SECONDS = 90;

    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();

    public AgentResponse getAgent(String agentName) {
        LOGGER.info("[AGT] Getting agent: {}", agentName);
        return new ValidatedCrudRequester<AgentResponse>(
                adminSpecification, Endpoint.AGENT, ResponseSpecs.okJson())
                .get(agentParams(agentName));
    }

    public boolean isAuthorized(String agentName) {
        AgentStatus info = new ValidatedCrudRequester<AgentStatus>(
                adminSpecification, Endpoint.AGENT_AUTHORIZED_INFO, ResponseSpecs.okJson())
                .get(agentParams(agentName));
        return Boolean.TRUE.equals(info.getStatus());
    }

    public void setAuthorized(String agentName, boolean authorized) {
        LOGGER.info("[AGT] Setting authorized={} for agent: {}", authorized, agentName);
        new CrudRequester(adminSpecification, Endpoint.AGENT_AUTHORIZED_INFO, ResponseSpecs.okJson())
                .put(agentParams(agentName), new AgentStatus(authorized));
    }

    public boolean isEnabled(String agentName) {
        AgentStatus info = new ValidatedCrudRequester<AgentStatus>(
                adminSpecification, Endpoint.AGENT_ENABLED_INFO, ResponseSpecs.okJson())
                .get(agentParams(agentName));
        return Boolean.TRUE.equals(info.getStatus());
    }

    public void setEnabled(String agentName, boolean enabled) {
        LOGGER.info("[AGT] Setting enabled={} for agent: {}", enabled, agentName);
        new CrudRequester(adminSpecification, Endpoint.AGENT_ENABLED_INFO, ResponseSpecs.okJson())
                .put(agentParams(agentName), new AgentStatus(enabled));
    }

    // AGT-01: агенты, готовые выполнять билды
    public List<AgentResponse> findReadyAgents() {
        LOGGER.info("[AGT-01] Looking for ready agents");
        AgentListResponse response = new ValidatedCrudRequester<AgentListResponse>(
                adminSpecification, Endpoint.AGENTS, ResponseSpecs.okJson())
                .getWithQueryResponse(Map.of(
                        "locator", "connected:true,authorized:true,enabled:true",
                        "fields", "agent(id,name,connected,authorized,enabled)"));
        return response.getAgent() == null ? List.of() : response.getAgent();
    }

    // Метод для QA 3: подготавливает настроенный build-агент и возвращает его
    public AgentResponse getReadyAgent() {
        LOGGER.info("[AGT-01] Preparing build agent: {}", BUILD_AGENT_NAME);
        setAuthorized(BUILD_AGENT_NAME, true);
        setEnabled(BUILD_AGENT_NAME, true);
        waitUntilConnected(BUILD_AGENT_NAME);
        return getAgent(BUILD_AGENT_NAME);
    }

    public void checkChangeAuthorizationForbidden(
            RequestSpecification userSpecification, String agentName, boolean authorized) {
        LOGGER.info("[AGT-10] Non-admin tries to set authorized={} for agent: {}", authorized, agentName);
        new CrudRequester(userSpecification, Endpoint.AGENT_AUTHORIZED_INFO, ResponseSpecs.forbidden())
                .put(agentParams(agentName), new AgentStatus(authorized));
    }

    private void waitUntilConnected(String agentName) {
        long deadline = System.currentTimeMillis() + CONNECT_TIMEOUT_SECONDS * 1000L;
        while (System.currentTimeMillis() < deadline) {
            if (Boolean.TRUE.equals(getAgent(agentName).getConnected())) {
                return;
            }
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for agent " + agentName, e);
            }
        }
        throw new IllegalStateException("Agent " + agentName + " is not connected after "
                + CONNECT_TIMEOUT_SECONDS + " seconds");
    }

    // authorized:any нужен, иначе неавторизованный агент не находится
    private Map<String, String> agentParams(String agentName) {
        return Map.of("agentLocator", "name:" + agentName + ",authorized:any");
    }


}
