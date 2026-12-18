package teamcity.api.requests.steps;

import common.storage.TestDataStorage;
import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.configs.Config;
import teamcity.api.models.*;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.requests.skeleton.QueryParam;
import teamcity.api.requests.skeleton.requesters.CrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedCrudRequester;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

public class AgentSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AgentSteps.class);

    // Dedicated agent for build tests, its name is set in config.properties
    public static final String BUILD_AGENT_NAME = Config.buildAgentName();

    private static final long POLL_INTERVAL_MILLIS = 2_000L;
    private static final int CONNECT_TIMEOUT_SECONDS = 90;

    private static final String READY_AGENT_FILTER = "connected:true,authorized:true,enabled:true";
    private static final String READY_AGENT_FIELDS = "agent(id,name,connected,authorized,enabled)";
    private static final String COMPATIBLE_BUILD_TYPE_FIELDS = "buildType(id)";
    private static final String ANY_AUTHORIZATION_FILTER = "authorized:any";
    private static final String LOCATOR_SEPARATOR = ",";

    private static final String COMPATIBLE_BUILD_TYPE_WAIT_DESCRIPTION = "compatible build type";
    private static final String AGENT_CONNECTION_WAIT_DESCRIPTION = "agent %s";

    private static final String RESTORE_AUTHORIZATION_DESCRIPTION = "Restore authorization of agent %s";
    private static final String RESTORE_ENABLED_DESCRIPTION = "Restore enabled state of agent %s";

    private final RequestSpecification userSpecification;

    public AgentSteps() {
        this(RequestSpecs.systemAdminSpec());
    }

    public AgentSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public AgentResponse getAgent(String agentName) {
        return Allure.step("Получить агента " + agentName, () -> {
            LOGGER.info("Getting agent: {}", agentName);
            return new ValidatedCrudRequester<AgentResponse>(
                    userSpecification, Endpoint.AGENT, ResponseSpecs.okJson())
                    .get(agentParams(agentName));
        });
    }

    public boolean isAuthorized(String agentName) {
        return Allure.step("Прочитать состояние авторизации агента " + agentName, () -> {
            AgentStatus info = new ValidatedCrudRequester<AgentStatus>(
                    userSpecification, Endpoint.AGENT_AUTHORIZED_INFO, ResponseSpecs.okJson())
                    .get(agentParams(agentName));
            return isTrue(info.getStatus());
        });
    }

    public void setAuthorized(String agentName, boolean authorized) {
        Allure.step(authorized ? "Авторизовать агента " + agentName : "Снять авторизацию агента " + agentName, () -> {
            LOGGER.info("Setting authorized={} for agent: {}", authorized, agentName);
            new CrudRequester(userSpecification, Endpoint.AGENT_AUTHORIZED_INFO, ResponseSpecs.okJson())
                    .put(agentParams(agentName), new AgentStatus(authorized));
        });
    }

    public boolean isEnabled(String agentName) {
        return Allure.step("Прочитать состояние включения агента " + agentName, () -> {
            AgentStatus info = new ValidatedCrudRequester<AgentStatus>(
                    userSpecification, Endpoint.AGENT_ENABLED_INFO, ResponseSpecs.okJson())
                    .get(agentParams(agentName));
            return isTrue(info.getStatus());
        });
    }

    public void setEnabled(String agentName, boolean enabled) {
        Allure.step(enabled ? "Включить агента " + agentName : "Отключить агента " + agentName, () -> {
            LOGGER.info("Setting enabled={} for agent: {}", enabled, agentName);
            new CrudRequester(userSpecification, Endpoint.AGENT_ENABLED_INFO, ResponseSpecs.okJson())
                    .put(agentParams(agentName), new AgentStatus(enabled));
        });
    }

    // Agents that are ready to run builds
    public List<AgentResponse> findReadyAgents() {
        return Allure.step("Найти подключённых, авторизованных и включённых агентов", () -> {
            LOGGER.info("Looking for ready agents");

            AgentListResponse response = new ValidatedCrudRequester<AgentListResponse>(
                    userSpecification, Endpoint.AGENTS, ResponseSpecs.okJson())
                    .get(Map.of(), Map.of(
                            QueryParam.LOCATOR.getValue(), READY_AGENT_FILTER,
                            QueryParam.FIELDS.getValue(), READY_AGENT_FIELDS));

            return response.getAgent() == null ? List.of() : response.getAgent();
        });
    }

    // Ids of build configurations compatible with the agent
    public List<String> getCompatibleBuildTypeIds(String agentName) {
        return Allure.step("Получить совместимые конфигурации сборки для агента " + agentName, () -> {
            LOGGER.info("Getting compatible build types for agent: {}", agentName);
            CompatibleBuildTypesResponse response = new ValidatedCrudRequester<CompatibleBuildTypesResponse>(
                    userSpecification, Endpoint.AGENT_COMPATIBLE_BUILD_TYPES, ResponseSpecs.okJson())
                    .get(agentParams(agentName),
                            Map.of(QueryParam.FIELDS.getValue(), COMPATIBLE_BUILD_TYPE_FIELDS));
            if (response.getBuildType() == null) {
                return List.of();
            }
            return response.getBuildType().stream()
                    .map(CompatibleBuildTypesResponse.BuildTypeRef::getId)
                    .toList();
        });
    }

    // Compatibility is not calculated instantly, so we wait with a timeout
    public boolean waitForCompatibleBuildType(String agentName, String buildTypeId, int timeoutSeconds) {
        return Allure.step("Ожидать совместимости агента " + agentName + " с конфигурацией " + buildTypeId, () -> {
            return waitUntil(
                    () -> getCompatibleBuildTypeIds(agentName).contains(buildTypeId),
                    timeoutSeconds,
                    COMPATIBLE_BUILD_TYPE_WAIT_DESCRIPTION);
        });
    }

    // Prepares the configured build agent and returns it
    public AgentResponse getReadyAgent() {
        return Allure.step("Подготовить агента " + BUILD_AGENT_NAME + " к выполнению сборок", () -> {
            LOGGER.info("Preparing build agent: {}", BUILD_AGENT_NAME);
            setAuthorized(BUILD_AGENT_NAME, true);
            setEnabled(BUILD_AGENT_NAME, true);
            waitUntilConnected();
            return getAgent(BUILD_AGENT_NAME);
        });
    }

    public void checkChangeAuthorizationForbidden(
            RequestSpecification userSpecification, String agentName, boolean authorized) {
        Allure.step("Проверить запрет изменения авторизации агента " + agentName + " без прав администратора", () -> {
            LOGGER.info("Non-admin tries to set authorized={} for agent: {}", authorized, agentName);
            new CrudRequester(userSpecification, Endpoint.AGENT_AUTHORIZED_INFO, ResponseSpecs.forbidden())
                    .put(agentParams(agentName), new AgentStatus(authorized));
        });
    }

    public void registerEnabledRestore(String agentName, boolean initiallyEnabled) {
        TestDataStorage.register(
                RESTORE_ENABLED_DESCRIPTION.formatted(agentName),
                () -> setEnabled(agentName, initiallyEnabled));
    }

    public void registerAgentStateRestore(String agentName) {
        boolean initiallyAuthorized = isAuthorized(agentName);
        boolean initiallyEnabled = isEnabled(agentName);

        TestDataStorage.register(
                RESTORE_AUTHORIZATION_DESCRIPTION.formatted(agentName),
                () -> setAuthorized(agentName, initiallyAuthorized));

        TestDataStorage.register(RESTORE_ENABLED_DESCRIPTION.formatted(agentName), () -> {
            setAuthorized(agentName, true);
            setEnabled(agentName, initiallyEnabled);
        });
    }

    private void waitUntilConnected() {
        boolean connected = waitUntil(
                () -> isTrue(getAgent(BUILD_AGENT_NAME).getConnected()),
                CONNECT_TIMEOUT_SECONDS,
                AGENT_CONNECTION_WAIT_DESCRIPTION.formatted(BUILD_AGENT_NAME));
        if (!connected) {
            throw new IllegalStateException("Agent " + BUILD_AGENT_NAME + " is not connected after "
                    + CONNECT_TIMEOUT_SECONDS + " seconds");
        }
    }

    private boolean waitUntil(BooleanSupplier condition, int timeoutSeconds, String waitingFor) {
        long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(timeoutSeconds);
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return true;
            }
            sleep(waitingFor);
        }
        return false;
    }

    private void sleep(String waitingFor) {
        try {
            Thread.sleep(POLL_INTERVAL_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for " + waitingFor, e);
        }
    }

    private boolean isTrue(Boolean value) {
        return Boolean.TRUE.equals(value);
    }

    // authorized:any is required, otherwise an unauthorized agent cannot be found
    private Map<String, String> agentParams(String agentName) {
        return PathParam.AGENT_LOCATOR.of(
                Locator.NAME.of(agentName) + LOCATOR_SEPARATOR + ANY_AUTHORIZATION_FILTER);
    }
}
