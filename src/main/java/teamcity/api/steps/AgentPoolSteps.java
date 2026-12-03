package teamcity.api.steps;

import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.*;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;
import teamcity.api.storage.TestDataStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class AgentPoolSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AgentPoolSteps.class);

    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();

    public AgentPoolResponse create(String name) {
        LOGGER.info("[AGT-06] Creating agent pool: {}", name);
        AgentPoolResponse pool = new ValidatedCrudRequester<AgentPoolResponse>(
                adminSpecification, Endpoint.AGENT_POOLS, ResponseSpecs.okJson())
                .post(new AgentPoolRequest(name));

        // пул удалит системный админ после теста
        registerPoolDeletion(pool.getId());
        return pool;
    }

    public AgentPoolResponse createWithRandomName() {
        return create("pool_" + UUID.randomUUID().toString().substring(0, 8));
    }

    public AgentPoolResponse get(int poolId) {
        return new ValidatedCrudRequester<AgentPoolResponse>(
                adminSpecification, Endpoint.AGENT_POOL, ResponseSpecs.okJson())
                .get(pool(poolId));
    }

    public void delete(int poolId) {
        LOGGER.info("[CLEANUP] Deleting agent pool: {}", poolId);

        new CrudRequester(adminSpecification, Endpoint.AGENT_POOL, ResponseSpecs.noContent())
                .delete(pool(poolId));
    }

    public void checkNotFound(int poolId) {
        new CrudRequester(adminSpecification, Endpoint.AGENT_POOL, ResponseSpecs.notFound())
                .get(pool(poolId));
    }

    public Response tryCreateDuplicate(String name) {
        LOGGER.info("[AGT-09] Creating pool with duplicate name: {}", name);

        return new CrudRequester(adminSpecification, Endpoint.AGENT_POOLS, new ResponseSpecBuilder().build())
                .post(new AgentPoolRequest(name))
                .extract()
                .response();
    }

    public List<Integer> getPoolIdsByName(String name) {
        ValidatedCrudRequester<AgentPoolsResponse> requester = new ValidatedCrudRequester<>(
                adminSpecification, Endpoint.AGENT_POOL_LIST, ResponseSpecs.okJson());
        List<Integer> matchingIds = new ArrayList<>();
        int start = 0;
        AgentPoolsResponse page;

        do {
            page = requester.get(Map.of(), Map.of(
                    "locator", "start:" + start,
                    "fields", "nextHref,agentPool(id,name)"));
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
    }

    public void registerPoolDeletion(int poolId) {
        TestDataStorage.registerDeletion("agent pool " + poolId, Endpoint.AGENT_POOL, pool(poolId));
    }

    public void addAgent(int poolId, int agentId) {
        LOGGER.info("[AGT-07] Moving agent {} to pool {}", agentId, poolId);

        new ValidatedCrudRequester<AgentResponse>(
                adminSpecification, Endpoint.AGENT_POOL_AGENTS, ResponseSpecs.okJson())
                .post(pool(poolId), new AgentRef(agentId));
    }

    public void registerAgentPoolRestore(int agentId, int originalPoolId) {
        TestDataStorage.register(
                "Вернуть агента " + agentId + " в пул " + originalPoolId,
                () -> addAgent(originalPoolId, agentId));
    }

    public void addProject(int poolId, String projectId) {
        LOGGER.info("[AGT-08] Attaching project {} to pool {}", projectId, poolId);

        new ValidatedCrudRequester<ProjectResponse>(
                adminSpecification, Endpoint.AGENT_POOL_PROJECTS, ResponseSpecs.okJson())
                .post(pool(poolId), new ProjectRef(projectId));
    }

    public void removeProject(int poolId, String projectId) {
        LOGGER.info("[AGT-08] Detaching project {} from pool {}", projectId, poolId);

        new CrudRequester(adminSpecification, Endpoint.AGENT_POOL_PROJECT, ResponseSpecs.noContent())
                .delete(Map.of(
                        PathParam.POOL_LOCATOR.getValue(), Locator.ID.of(Integer.toString(poolId)),
                        PathParam.PROJECT_LOCATOR.getValue(), Locator.ID.of(projectId)));
    }

    private Map<String, String> pool(int poolId) {
        return PathParam.POOL_LOCATOR.of(Locator.ID.of(Integer.toString(poolId)));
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

    public List<Integer> getPoolIdsAndRegisterUnexpectedPools(
            String poolName, List<Integer> poolIdsBefore) {
        List<Integer> poolIdsAfter = getPoolIdsByName(poolName);

        poolIdsAfter.stream()
                .filter(id -> !poolIdsBefore.contains(id))
                .forEach(this::registerPoolDeletion);

        return poolIdsAfter;
    }

}