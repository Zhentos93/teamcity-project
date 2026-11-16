package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.AgentResponse;
import teamcity.api.models.AgentStatus;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.Map;

public class AgentSteps {
    private static final Logger LOGGER = LoggerFactory.getLogger(AgentSteps.class);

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

    private Map<String, String> agentParams(String agentName) {
        return Map.of("agentLocator", "name:" + agentName + ",authorized:any");
    }
}