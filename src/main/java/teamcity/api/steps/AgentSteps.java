package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.configs.Config;
import teamcity.api.models.AgentListResponse;
import teamcity.api.models.AgentResponse;
import teamcity.api.models.AgentStatus;
import teamcity.api.models.CompatibleBuildTypesResponse;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.List;
import java.util.Map;

public class AgentSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AgentSteps.class);
    private static final long POLL_INTERVAL_MILLIS = 2_000L;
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
                .get(Map.of(), Map.of(
                        "locator", "connected:true,authorized:true,enabled:true",
                        "fields", "agent(id,name,connected,authorized,enabled)"));
        return response.getAgent() == null ? List.of() : response.getAgent();
    }

    // AGT-01 (часть 2): id конфигураций, совместимых с агентом
    public List<String> getCompatibleBuildTypeIds(String agentName) {
        LOGGER.info("[AGT-01] Getting compatible build types for agent: {}", agentName);
        CompatibleBuildTypesResponse response = new ValidatedCrudRequester<CompatibleBuildTypesResponse>(
                adminSpecification, Endpoint.AGENT_COMPATIBLE_BUILD_TYPES, ResponseSpecs.okJson())
                .get(agentParams(agentName), Map.of("fields", "buildType(id)"));
        if (response.getBuildType() == null) {
            return List.of();
        }
        return response.getBuildType().stream()
                .map(CompatibleBuildTypesResponse.BuildTypeRef::getId)
                .toList();
    }

    // Совместимость считается не мгновенно, поэтому ждём с таймаутом
    public boolean waitForCompatibleBuildType(String agentName, String buildTypeId, int timeoutSeconds) {
        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        while (System.currentTimeMillis() < deadline) {
            if (getCompatibleBuildTypeIds(agentName).contains(buildTypeId)) {
                return true;
            }
            sleep(2000, "compatible build type");
        }
        return false;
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
            sleep(2000, "agent " + agentName);
        }
        throw new IllegalStateException("Agent " + agentName + " is not connected after "
                + CONNECT_TIMEOUT_SECONDS + " seconds");
    }

    private void sleep(long millis, String waitingFor) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for " + waitingFor, e);
        }
    }

    // authorized:any нужен, иначе неавторизованный агент не находится
    private Map<String, String> agentParams(String agentName) {
        return Map.of("agentLocator", "name:" + agentName + ",authorized:any");
    }
}