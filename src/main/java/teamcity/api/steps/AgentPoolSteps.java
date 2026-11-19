package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.AgentPoolRequest;
import teamcity.api.models.AgentPoolResponse;
import teamcity.api.models.AgentRef;
import teamcity.api.models.AgentResponse;
import teamcity.api.models.ProjectRef;
import teamcity.api.models.ProjectResponse;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AgentPoolSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AgentPoolSteps.class);
    public static final int DEFAULT_POOL_ID = 0;

    private final RequestSpecification adminSpecification = RequestSpecs.systemAdminSpec();
    private final List<Integer> createdPoolIds = new ArrayList<>();

    public AgentPoolResponse create(String name) {
        LOGGER.info("[AGT-06] Creating agent pool: {}", name);
        AgentPoolResponse pool = new ValidatedCrudRequester<AgentPoolResponse>(
                adminSpecification, Endpoint.AGENT_POOLS, ResponseSpecs.okJson())
                .post(new AgentPoolRequest(name));
        createdPoolIds.add(pool.getId());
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
        createdPoolIds.remove(Integer.valueOf(poolId));
    }

    public void deleteCreatedPools() {
        // копия списка, потому что delete() изменяет createdPoolIds
        new ArrayList<>(createdPoolIds).forEach(this::delete);
    }

    public void checkNotFound(int poolId) {
        new CrudRequester(adminSpecification, Endpoint.AGENT_POOL, ResponseSpecs.notFound())
                .get(pool(poolId));
    }

    public void checkDuplicateRejected(String name) {
        LOGGER.info("[AGT-09] Creating pool with duplicate name: {}", name);
        new CrudRequester(adminSpecification, Endpoint.AGENT_POOLS, ResponseSpecs.badRequest())
                .post(new AgentPoolRequest(name));
    }

    public void addAgent(int poolId, int agentId) {
        LOGGER.info("[AGT-07] Moving agent {} to pool {}", agentId, poolId);
        new ValidatedCrudRequester<AgentResponse>(
                adminSpecification, Endpoint.AGENT_POOL_AGENTS, ResponseSpecs.okJson())
                .post(pool(poolId), new AgentRef(agentId));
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
                        "poolLocator", "id:" + poolId,
                        "projectLocator", "id:" + projectId));
    }

    private Map<String, String> pool(int poolId) {
        return Map.of("poolLocator", "id:" + poolId);
    }
}