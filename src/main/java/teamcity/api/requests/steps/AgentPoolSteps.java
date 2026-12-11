package teamcity.api.requests.steps;

import common.storage.TestDataStorage;
import io.qameta.allure.Allure;
import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.*;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.requests.skeleton.QueryParam;
import teamcity.api.requests.skeleton.requesters.CrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedCrudRequester;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.*;

public class AgentPoolSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AgentPoolSteps.class);

    private static final String AGENT_POOL_LIST_FIELDS = "nextHref,agentPool(id,name)";

    private static final String POOL_NAME_PREFIX = "pool_";
    private static final int RANDOM_SUFFIX_LENGTH = 8;

    private static final String POOL_DELETION_DESCRIPTION = "agent pool %d";
    private static final String AGENT_RESTORE_DESCRIPTION = "Move agent %d back to pool %d";

    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();

    public AgentPoolResponse create(String name) {
        return Allure.step("Создать пул агентов " + name, () -> {
            LOGGER.info("Creating agent pool: {}", name);
            AgentPoolResponse pool = new ValidatedCrudRequester<AgentPoolResponse>(
                    adminSpecification, Endpoint.AGENT_POOLS, ResponseSpecs.okJson())
                    .post(new AgentPoolRequest(name));

            // The pool is deleted by the system admin after the test
            registerPoolDeletion(pool.getId());
            return pool;
        });
    }

    public AgentPoolResponse createWithRandomName() {
        return create(randomPoolName());
    }

    public AgentPoolResponse get(int poolId) {
        return Allure.step("Получить пул агентов " + poolId, () -> {
            return new ValidatedCrudRequester<AgentPoolResponse>(
                    adminSpecification, Endpoint.AGENT_POOL, ResponseSpecs.okJson())
                    .get(pool(poolId));
        });
    }

    public void delete(int poolId) {
        Allure.step("Удалить пул агентов " + poolId, () -> {
            LOGGER.info("Deleting agent pool: {}", poolId);

            new CrudRequester(adminSpecification, Endpoint.AGENT_POOL, ResponseSpecs.noContent())
                    .delete(pool(poolId));
        });
    }

    public void checkNotFound(int poolId) {
        Allure.step("Проверить отсутствие пула агентов " + poolId, () -> {
            new CrudRequester(adminSpecification, Endpoint.AGENT_POOL, ResponseSpecs.notFound())
                    .get(pool(poolId));
        });
    }

    public Response tryCreateDuplicate(String name) {
        return Allure.step("Отправить запрос создания пула с повторяющимся именем " + name, () -> {
            LOGGER.info("Creating pool with duplicate name: {}", name);

            return new CrudRequester(adminSpecification, Endpoint.AGENT_POOLS, new ResponseSpecBuilder().build())
                    .post(new AgentPoolRequest(name))
                    .extract()
                    .response();
        });
    }

    public List<Integer> getPoolIdsByName(String name) {
        return Allure.step("Найти пулы агентов с именем " + name, () -> {
            ValidatedCrudRequester<AgentPoolsResponse> requester = new ValidatedCrudRequester<>(
                    adminSpecification, Endpoint.AGENT_POOL_LIST, ResponseSpecs.okJson());
            List<Integer> matchingIds = new ArrayList<>();
            int start = 0;
            AgentPoolsResponse page;

            do {
                page = requester.get(
                        Map.of(), Map.of(
                                QueryParam.LOCATOR.getValue(), Locator.START.of(Integer.toString(start)),
                                QueryParam.FIELDS.getValue(), AGENT_POOL_LIST_FIELDS
                        )
                );
                List<AgentPoolResponse> pools = Objects.requireNonNullElse(page.getAgentPool(), List.of());
                if (page.getNextHref() != null && pools.isEmpty()) {
                    throw new IllegalStateException("TeamCity returned an empty page with a next page at offset " + start);
                }
                pools.stream()
                        .filter(pool -> name.equals(pool.getName()))
                        .map(AgentPoolResponse::getId)
                        .forEach(matchingIds::add);
                start += pools.size();
            } while (page.getNextHref() != null);

            return matchingIds;
        });
    }

    public void registerPoolDeletion(int poolId) {
        TestDataStorage.registerDeletion(POOL_DELETION_DESCRIPTION.formatted(poolId), Endpoint.AGENT_POOL, pool(poolId));
    }

    public void addAgent(int poolId, int agentId) {
        Allure.step("Переместить агента " + agentId + " в пул " + poolId, () -> {
            LOGGER.info("Moving agent {} to pool {}", agentId, poolId);

            new ValidatedCrudRequester<AgentResponse>(
                    adminSpecification, Endpoint.AGENT_POOL_AGENTS, ResponseSpecs.okJson())
                    .post(pool(poolId), new AgentRef(agentId));
        });
    }

    public void registerAgentPoolRestore(int agentId, int originalPoolId) {
        TestDataStorage.register(
                AGENT_RESTORE_DESCRIPTION.formatted(agentId, originalPoolId),
                () -> addAgent(originalPoolId, agentId)
        );
    }

    public void addProject(int poolId, String projectId) {
        Allure.step("Привязать проект " + projectId + " к пулу агентов " + poolId, () -> {
            LOGGER.info("Attaching project {} to pool {}", projectId, poolId);

            new ValidatedCrudRequester<ProjectResponse>(
                    adminSpecification, Endpoint.AGENT_POOL_PROJECTS, ResponseSpecs.okJson())
                    .post(pool(poolId), new ProjectRef(projectId));
        });
    }

    public void removeProject(int poolId, String projectId) {
        Allure.step("Отвязать проект " + projectId + " от пула агентов " + poolId, () -> {
            LOGGER.info("Detaching project {} from pool {}", projectId, poolId);

            new CrudRequester(adminSpecification, Endpoint.AGENT_POOL_PROJECT, ResponseSpecs.noContent())
                    .delete(Map.of(
                            PathParam.POOL_LOCATOR.getValue(), idLocator(poolId),
                            PathParam.PROJECT_LOCATOR.getValue(), Locator.ID.of(projectId)
                    ));
        });
    }

    public List<String> getProjectIds(int poolId) {
        AgentPoolResponse.Projects projects = get(poolId).getProjects();
        if (projects == null || projects.getProject() == null) {
            return List.of();
        }
        return projects.getProject().stream()
                .map(ProjectResponse::getId)
                .toList();
    }

    public List<Integer> getPoolIdsAndRegisterUnexpectedPools(String poolName, List<Integer> poolIdsBefore) {
        List<Integer> poolIdsAfter = getPoolIdsByName(poolName);

        poolIdsAfter.stream()
                .filter(id -> !poolIdsBefore.contains(id))
                .forEach(this::registerPoolDeletion);

        return poolIdsAfter;
    }

    private String randomPoolName() {
        return POOL_NAME_PREFIX + UUID.randomUUID()
                .toString()
                .substring(0, RANDOM_SUFFIX_LENGTH);
    }

    private String idLocator(int id) {
        return Locator.ID.of(Integer.toString(id));
    }

    private Map<String, String> pool(int poolId) {
        return PathParam.POOL_LOCATOR.of(idLocator(poolId));
    }
}
