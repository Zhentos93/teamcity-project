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
import teamcity.api.steps.UserSteps;

import java.util.ArrayList;
import java.util.List;

@ExtendWith(SoftAssertionsExtension.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class BaseApiTest {
    private static final Logger LOGGER = LoggerFactory.getLogger(BaseApiTest.class);

    protected ProjectSteps projectSteps;

    protected AdminSteps adminSteps;
    private CreateUserRequest clientUser;
    private String projectIdForCleanup;
    private final List<CreateUserRequest> usersForCleanup = new ArrayList<>();

    @InjectSoftAssertions
    protected SoftAssertions softly;

    @BeforeAll
    void prepareProjectAdministrator() {
        LOGGER.info("[SETUP] Starting test environment preparation");
        adminSteps = new AdminSteps();
        clientUser = adminSteps.createProjectAdministrator();
        projectSteps = new ProjectSteps(
                new UserSteps().authenticatedSpec(clientUser));
        LOGGER.info("[SETUP] Test environment is ready");
    }

    @AfterEach
    void deleteCreatedProject() {
        if (projectIdForCleanup != null) {
            projectSteps.delete(projectIdForCleanup);
            projectIdForCleanup = null;
        }
    }

    @AfterEach
    void deleteCreatedUsers() {
        usersForCleanup.forEach(adminSteps::deleteUser);
        usersForCleanup.clear();
    }

    @AfterAll
    void deleteProjectAdministrator() {
        if (adminSteps != null) {
            adminSteps.deleteUser(clientUser);
        }
        LOGGER.info("[CLEANUP] Test environment cleanup completed");
    }

    protected void registerProjectForCleanup(String projectId) {
        projectIdForCleanup = projectId;
    }

    protected void registerUserForCleanup(CreateUserRequest user) {
        usersForCleanup.add(user);
    }
}
