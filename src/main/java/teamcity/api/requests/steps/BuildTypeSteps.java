package teamcity.api.requests.steps;

import common.storage.TestDataStorage;
import io.qameta.allure.Allure;
import io.restassured.specification.RequestSpecification;
import teamcity.api.models.*;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.requests.skeleton.QueryParam;
import teamcity.api.requests.skeleton.requesters.CrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedGetAllRequester;
import teamcity.api.specs.ResponseSpecs;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BuildTypeSteps {
    private static final String ARTIFACT_RULES_SETTING = "artifactRules";

    private final RequestSpecification userSpecification;

    public BuildTypeSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    // создание Build Configuration
    public BuildTypeResponse createBuildConfiguration(String projectId, CreateBuildTypeRequest buildType) {
        return Allure.step("Создать конфигурацию сборки в проекте " + projectId, () -> {
            BuildTypeResponse createdBuildType = new ValidatedCrudRequester<BuildTypeResponse>(
                    userSpecification, Endpoint.PROJECT_BUILD_TYPES, ResponseSpecs.okJson())
                    .post(PathParam.PROJECT_LOCATOR.of(Locator.ID.of(projectId)), buildType);

            // билд конфигурацию удалит системный админ после теста
            // (если её проект удалится раньше, будет 404 — это нормально)
            TestDataStorage.registerDeletion(
                    "build type " + createdBuildType.getId(),
                    Endpoint.BUILD_TYPE,
                    PathParam.BT_LOCATOR.of(Locator.ID.of(createdBuildType.getId()))
            );

            return createdBuildType;
        });
    }

    // запросить билд конфиг по id и убедиться, что ответ 200
    public BuildTypeResponse getBuildConfigurationByBuildTypeId(String buildTypeId) {
        return Allure.step("Получить конфигурацию сборки " + buildTypeId, () -> {
            BuildTypeResponse foundBuildTypeByBuildTypeId = new ValidatedCrudRequester<BuildTypeResponse>(
                    userSpecification, Endpoint.BUILD_TYPE, ResponseSpecs.okJson())
                    .get(PathParam.BT_LOCATOR.of(Locator.ID.of(buildTypeId)));
            return foundBuildTypeByBuildTypeId;
        });
    }

    // базовый: тип и проперти приходят снаружи
    public BuildStepResponse createBuildStep(BuildStepType type, String buildTypeId, List<Property> properties) {
        return Allure.step("Добавить шаг " + type + " в конфигурацию сборки " + buildTypeId, () -> {
            CreateBuildStepRequest step = CreateBuildStepRequest.builder()
                    .type(type)
                    .properties(PropertiesDto.builder()
                            .property(properties)
                            .build()
                    )
                    .build();

            return new ValidatedCrudRequester<BuildStepResponse>(
                    userSpecification, Endpoint.BUILD_TYPE_STEPS, ResponseSpecs.okJson())
                    .post(PathParam.BT_LOCATOR.of(Locator.ID.of(buildTypeId)), step);
        });
    }

    public BuildStepResponse createSuccessfulCommandLineStep(String buildTypeId) {
        return createCommandLineStep(buildTypeId, CommandLineScript.SUCCESS);
    }

    // падающий шаг: сборка с ним завершится FAILURE
    public BuildStepResponse createFailedBuildStep(String buildTypeId) {
        return createCommandLineStep(buildTypeId, CommandLineScript.FAILURE);
    }

    // общая часть шагов Command Line: отличаются только скриптом
    private BuildStepResponse createCommandLineStep(String buildTypeId, CommandLineScript script) {
        return createBuildStep(
                BuildStepType.COMMAND_LINE,
                buildTypeId,
                List.of(
                        StepProperty.USE_CUSTOM_SCRIPT.with(Boolean.TRUE.toString()),
                        StepProperty.SCRIPT_CONTENT.with(script.getContent())
                )
        );
    }

    // получить все шаги билд-конфигурации
    public BuildStepsResponse getSteps(String buildTypeId) {
        return Allure.step("Получить шаги конфигурации сборки " + buildTypeId, () -> {
            return new ValidatedGetAllRequester<BuildStepsResponse>(
                    userSpecification, Endpoint.BUILD_TYPE_STEPS_LIST, ResponseSpecs.okJson())
                    .getAll(PathParam.BT_LOCATOR.of(Locator.ID.of(buildTypeId)));
        });
    }

    public BuildStepsResponse getSteps(String buildTypeId, String fields) {
        return Allure.step("Получить шаги конфигурации сборки " + buildTypeId, () -> {
            return new ValidatedCrudRequester<BuildStepsResponse>(
                    userSpecification, Endpoint.BUILD_TYPE_STEPS_LIST, ResponseSpecs.okJson())
                    .get(PathParam.BT_LOCATOR.of(Locator.ID.of(buildTypeId)), Map.of(QueryParam.FIELDS.getValue(), fields));
        });
    }

    public void setBuildStepProperty(String buildTypeId, String stepId, Property property) {
        Allure.step("Изменить параметр " + property.getName() + " шага " + stepId
                + " конфигурации " + buildTypeId, () -> {
            new CrudRequester(userSpecification, Endpoint.BUILD_TYPE_STEP_PARAMETER, ResponseSpecs.ok())
                    .putText(
                            Map.of(
                                    PathParam.BT_LOCATOR.getValue(), Locator.ID.of(buildTypeId),
                                    PathParam.STEP_ID.getValue(), stepId,
                                    PathParam.FIELD.getValue(), property.getName()
                            ),
                            property.getValue()
                    );
        });
    }

    public void setArtifactRules(String buildTypeId, String artifactRules) {
        Allure.step("Задать правила публикации артефактов конфигурации " + buildTypeId, () -> {
            new CrudRequester(userSpecification, Endpoint.BUILD_TYPE_SETTING, ResponseSpecs.ok())
                    .putText(
                            Map.of(
                                    PathParam.BT_LOCATOR.getValue(),
                                    Locator.ID.of(buildTypeId),
                                    PathParam.FIELD.getValue(), ARTIFACT_RULES_SETTING
                            ),
                            artifactRules
                    );
        });
    }

    // получить все триггеры билд-конфигурации
    public BuildTriggersResponse getTriggers(String buildTypeId) {
        return Allure.step("Получить триггеры конфигурации сборки " + buildTypeId, () -> {
            return new ValidatedGetAllRequester<BuildTriggersResponse>(
                    userSpecification, Endpoint.BUILD_TYPE_TRIGGERS_LIST, ResponseSpecs.okJson())
                    .getAll(PathParam.BT_LOCATOR.of(Locator.ID.of(buildTypeId)));
        });
    }

    // добавление agent requirement к build configuration
    public AgentRequirementResponse addAgentRequirement(String buildTypeId, AgentRequirementRequest requirement) {
        return Allure.step("Добавить требование к агенту для конфигурации " + buildTypeId, () -> {
            return new ValidatedCrudRequester<AgentRequirementResponse>(
                    userSpecification, Endpoint.AGENT_REQUIREMENTS, ResponseSpecs.okJson())
                    .post(PathParam.BT_LOCATOR.of(Locator.ID.of(buildTypeId)), requirement);
        });
    }

    // требование «имя агента равно agentName»
    public AgentRequirementResponse addAgentRequirementForAgentName(String buildTypeId, String agentName) {
        AgentRequirementRequest requirement = AgentRequirementRequest.builder()
                .type(AgentRequirementType.EQUALS.getValue())
                .properties(PropertiesDto.builder()
                        .property(List.of(
                                RequirementProperty.PROPERTY_NAME.with(AgentParameter.AGENT_NAME.getKey()),
                                RequirementProperty.PROPERTY_VALUE.with(agentName)
                        ))
                        .build())
                .build();

        return addAgentRequirement(buildTypeId, requirement);
    }

    // требование к агенту, которого не существует: ни один агент не подойдёт
    public AgentRequirementResponse addAgentRequirementWithUnavailableName(String buildTypeId) {
        String agentName = UUID.randomUUID().toString();
        return addAgentRequirementForAgentName(buildTypeId, agentName);
    }
}
