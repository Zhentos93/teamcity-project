package teamcity.ui;

import common.annotations.AdminSession;
import io.qameta.allure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import teamcity.api.annotations.WithBuildType;
import teamcity.api.annotations.WithProject;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.BuildTypeResponse;
import teamcity.api.models.BuildStepResponse;
import teamcity.api.models.BuildStepType;
import teamcity.api.models.BuildStepsResponse;
import teamcity.api.models.BuildTriggerType;
import teamcity.api.models.BuildTriggersResponse;
import teamcity.api.models.CommandLineScript;
import teamcity.api.models.CreateBuildTypeRequest;
import teamcity.api.models.ProjectResponse;
import teamcity.api.models.comparison.ModelAssertions;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.BuildTypeSteps;
import teamcity.ui.pages.BuildConfigurationOverviewPage;
import teamcity.ui.pages.BuildConfigurationSettingsPage;
import teamcity.ui.pages.BuildStepsPage;
import teamcity.ui.pages.ProjectPage;
import teamcity.ui.pages.TriggersPage;

import java.util.UUID;

@Epic("TeamCity On-Premises")
@Feature("BuildConfiguration UI")
@Owner("Валерия")
public class BuildConfigurationUiTest extends BaseUITest {

    @Test
    @AdminSession
    @WithProject
    @Tag("P1")
    @Story("UI-BT-01")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("UI-BT-01 Админ создаёт Build Configuration вручную со страницы проекта")
    void adminCanCreateBuildConfigurationManually(ProjectResponse project) {
        String name = RandomModelGenerator.generate(CreateBuildTypeRequest.class).getName();

        BuildConfigurationSettingsPage settings = new ProjectPage().open(project.getId())
                .createBuildConfiguration()
                .createWithoutRepository(name)
                .checkItIsCorrectPage()
                .checkName(name);

        // независимая проверка по API: конфигурация действительно создана в нужном проекте
        BuildTypeResponse fromServer = new BuildTypeSteps(RequestSpecs.systemAdminSpec())
                .getBuildConfigurationByBuildTypeId(settings.getBuildTypeId());
        softly.assertThat(fromServer.getName()).as("name").isEqualTo(name);
        new ModelAssertions(softly).assertThatModels("buildType.project", project, fromServer);
    }

    @Test
    @AdminSession
    @WithProject
    @WithBuildType
    @Tag("P1")
    @Story("UI-BT-02")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("UI-BT-02 Админ добавляет шаг Command Line, шаг виден в списке")
    void adminCanAddCommandLineStep(BuildTypeResponse buildType) {
        String stepName = "QA1 Step " + UUID.randomUUID().toString().substring(0, 8);
        String script = CommandLineScript.SUCCESS.getContent();

        new BuildStepsPage().open(buildType.getId())
                .addBuildStep()
                .chooseCommandLine()
                .fill(stepName, script)
                .save()
                .getStep(stepName)
                .checkScript(script);

        // независимая проверка по API: в конфигурации ровно один шаг с этим названием и типом Command Line
        BuildStepsResponse steps = new BuildTypeSteps(RequestSpecs.systemAdminSpec()).getSteps(buildType.getId());
        softly.assertThat(steps.getCount()).as("количество шагов").isEqualTo(1);
        softly.assertThat(steps.getStep()).extracting(BuildStepResponse::getName).containsExactly(stepName);
        softly.assertThat(steps.getStep()).extracting(BuildStepResponse::getType).containsExactly(BuildStepType.COMMAND_LINE);
    }

    @Test
    @AdminSession
    @WithProject
    @WithBuildType
    @Tag("P2")
    @Story("UI-BT-03")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("UI-BT-03 Админ добавляет VCS Trigger, триггер виден в списке")
    void adminCanAddVcsTrigger(BuildTypeResponse buildType) {
        new TriggersPage().open(buildType.getId())
                .addTrigger()
                .chooseVcsTrigger()
                .save()
                .checkTriggerInList("VCS Trigger");

        // независимая проверка по API: в конфигурации ровно один триггер типа VCS
        BuildTriggersResponse triggers = new BuildTypeSteps(RequestSpecs.systemAdminSpec()).getTriggers(buildType.getId());
        softly.assertThat(triggers.getCount()).as("количество триггеров").isEqualTo(1);
        softly.assertThat(triggers.getTrigger()).extracting(t -> t.getType()).containsExactly(BuildTriggerType.VCS);
    }

    @Test
    @AdminSession
    @WithProject
    @WithBuildType
    @Tag("P2")
    @Story("UI-BT-04")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("UI-BT-04 Pause ставит на конфигурацию метку Paused")
    void adminCanPauseBuildConfiguration(BuildTypeResponse buildType) {
        new BuildConfigurationOverviewPage().open(buildType.getId())
                .pause()
                .shouldBePaused();

        // независимая проверка по API: paused приходит в ответе только у приостановленной конфигурации
        softly.assertThat(new BuildTypeSteps(RequestSpecs.systemAdminSpec())
                        .getBuildConfigurationByBuildTypeId(buildType.getId()).getPaused())
                .as("paused").isTrue();
    }
}
