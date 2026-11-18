package teamcity.api;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.InjectSoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.steps.AdminSteps;
import teamcity.api.steps.ProjectSteps;

import java.util.ArrayList;
import java.util.List;

// TODO - может вынести логику очистки как-то? или норм?
@ExtendWith(SoftAssertionsExtension.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class BaseApiTest {
    private static final Logger LOGGER = LoggerFactory.getLogger(BaseApiTest.class);
    protected final AdminSteps adminSteps = new AdminSteps();

    @InjectSoftAssertions
    protected SoftAssertions softly;

    private final List<String> projectsForCleanup = new ArrayList<>();
    private final List<CreateUserRequest> usersForCleanup = new ArrayList<>();

    protected void registerProjectForCleanup(String projectId) {
        projectsForCleanup.add(projectId);
    }

    protected void registerUserForCleanup(CreateUserRequest user) {
        usersForCleanup.add(user);
    }

    @AfterEach
    void cleanUpTestData() {
        // удаляем под системным админом: уборка не зависит от прав того, кто создавал
        ProjectSteps adminProjects = new ProjectSteps(RequestSpecs.systemAdminSpec());

        // сначала проекты (вложенные раньше родителей), потом пользователи
        for (String projectId : projectsForCleanup.reversed()) {
            try {
                adminProjects.delete(projectId);
            } catch (RuntimeException e) {
                LOGGER.warn("[CLEANUP] Не удалось удалить проект {}", projectId, e);
            }
        }

        for (CreateUserRequest user : usersForCleanup) {
            try {
                adminSteps.deleteUser(user);
            } catch (RuntimeException e) {
                LOGGER.warn("[CLEANUP] Не удалось удалить пользователя {}", user.getUsername(), e);
            }
        }

        projectsForCleanup.clear();
        usersForCleanup.clear();
    }
}
