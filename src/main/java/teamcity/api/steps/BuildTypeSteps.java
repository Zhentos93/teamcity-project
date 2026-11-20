package teamcity.api.steps;

import io.restassured.specification.RequestSpecification;
import teamcity.api.models.*;
import teamcity.api.requests.requesters.CrudRequester;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.requesters.ValidatedGetAllRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.specs.ResponseSpecs;
import teamcity.api.storage.TestDataStorage;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BuildTypeSteps {

    private final RequestSpecification userSpecification;

    public BuildTypeSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    // создание Build Configuration
    public BuildTypeResponse createBuildConfiguration(String projectId, CreateBuildTypeRequest buildType) {

        BuildTypeResponse createdBuildType = new ValidatedCrudRequester<BuildTypeResponse>(
                userSpecification, Endpoint.PROJECT_BUILD_TYPES, ResponseSpecs.okJson())
                .post(Map.of("projectLocator", projectId), buildType);

        // билд конфигурацию удалит системный админ после теста
        // (если её проект удалится раньше, будет 404 — это нормально)
        TestDataStorage.registerDeletion(
                "build type " + createdBuildType.getId(),
                Endpoint.BUILD_TYPE,
                Map.of("btLocator", "id:" + createdBuildType.getId()));

        return createdBuildType;
    }

    // запросить билд конфиг по id и убедиться, что ответ 200
    public BuildTypeResponse getBuildConfigurationByBuildTypeId(String buildTypeId) {
        BuildTypeResponse foundBuildTypeByBuildTypeId = new ValidatedCrudRequester<BuildTypeResponse>(
                userSpecification, Endpoint.BUILD_TYPE, ResponseSpecs.okJson())
                .get(Map.of("btLocator", buildTypeId));
        return foundBuildTypeByBuildTypeId;
    }

    public void deleteBuildConfiguration(String buildTypeId) {
        new CrudRequester(userSpecification, Endpoint.BUILD_TYPE, ResponseSpecs.noContent())
                .delete(Map.of("btLocator", "id:" + buildTypeId));
    }

    // базовый: тип и проперти приходят снаружи
    public BuildStepResponse createBuildStep(BuildStepType type, String buildTypeId, List<Property> properties) {
        CreateBuildStepRequest step = CreateBuildStepRequest.builder()
                .type(type)
                .properties(PropertiesDto.builder()
                        .property(properties)
                        .build())
                .build();

        return new ValidatedCrudRequester<BuildStepResponse>(
                userSpecification, Endpoint.BUILD_TYPE_STEPS, ResponseSpecs.okJson())
                .post(Map.of("buildTypeLocator", buildTypeId), step);
    }


    public BuildStepResponse createSuccessfulCommandLineStep(String buildTypeId) {
        return createBuildStep(BuildStepType.COMMAND_LINE, buildTypeId, List.of(
                new Property("use.custom.script", "true"),
                new Property("script.content", "echo hello")));
    }

    // падающий шаг: сборка с ним завершится FAILURE - изменить заранее заданный список проперти
    public BuildStepResponse createFailedBuildStep(String buildTypeId) {
        return createBuildStep(BuildStepType.COMMAND_LINE, buildTypeId, List.of(
                new Property("use.custom.script", "true"),
                new Property("script.content", "exit 1")));
    }

    // получить все шаги билд-конфигурации
    public BuildStepsResponse getSteps(String buildTypeId) {
        return new ValidatedGetAllRequester<BuildStepsResponse>(
                userSpecification, Endpoint.BUILD_TYPE_STEPS_LIST, ResponseSpecs.okJson())
                .getAll(Map.of("buildTypeLocator", buildTypeId));
    }

    // добавление agent requirement к build configuration
    public AgentRequirementResponse addAgentRequirement(String buildTypeId, AgentRequirementRequest requirement) {
        return new ValidatedCrudRequester<AgentRequirementResponse>(
                userSpecification, Endpoint.AGENT_REQUIREMENTS, ResponseSpecs.okJson())
                .post(Map.of("btLocator", buildTypeId), requirement);
    }

    public AgentRequirementResponse addAgentRequirementWithUnavailableName(String buildTypeId) {
        String unavailableAgentName = UUID.randomUUID().toString();

        AgentRequirementRequest requirement = AgentRequirementRequest.builder()
                .type("equals")
                .properties(PropertiesDto.builder()
                        .property(List.of(
                                new Property("property-name", "teamcity.agent.name"),
                                new Property("property-value", unavailableAgentName)))
                        .build())
                .build();

        return addAgentRequirement(buildTypeId, requirement);
    }
}
