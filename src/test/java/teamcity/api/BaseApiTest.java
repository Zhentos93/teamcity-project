package teamcity.api;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.InjectSoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import teamcity.api.steps.AdminSteps;
import teamcity.api.steps.AgentPoolSteps;
import teamcity.api.steps.BuildScenarioSteps;
import teamcity.api.extensions.TestDataCleanupExtension;

/**
 * Базовый класс API-тестов.
 * <p>
 * Очисткой данных НЕ занимается: это делает TestDataCleanupExtension + TestDataStorage.
 * Поэтому при появлении новой сущности (VCS root, шаблон, группа ...) этот класс менять не нужно.
 */
@ExtendWith({SoftAssertionsExtension.class, TestDataCleanupExtension.class})
public abstract class BaseApiTest {

    protected final AdminSteps adminSteps = new AdminSteps();
    protected final AgentPoolSteps poolSteps = new AgentPoolSteps();
    protected final BuildScenarioSteps buildScenarioSteps = new BuildScenarioSteps();

    @InjectSoftAssertions
    protected SoftAssertions softly;
}
