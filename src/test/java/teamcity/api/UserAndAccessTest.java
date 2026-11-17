package teamcity.api;

import io.qameta.allure.*;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.CreateUserRequest;
import teamcity.api.models.UpdateUserNameRequest;
import teamcity.api.models.UserResponse;

@Epic("TeamCity On-Premises")
@Feature("Users and access")
@Owner("Виктория")
public class UserAndAccessTest extends BaseApiTest {

    @Test
    @Tag("P0")
    @Story("USR-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("USR-01 Создание пользователя")
    void adminCanCreateUser() {
        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        UserResponse created = adminSteps.createUser(request);
        registerUserForCleanup(request);

        UserResponse fromServer = adminSteps.getUser(request.getUsername());

        SoftAssertions softly = new SoftAssertions();
        softly.assertThat(created.getId()).as("id созданного пользователя").isNotNull();
        softly.assertThat(created.getUsername()).as("username в ответе").isEqualTo(request.getUsername());
        softly.assertThat(fromServer.getId()).as("пользователь найден по username").isEqualTo(created.getId());
        softly.assertAll();
    }

    @Test
    @Tag("P1")
    @Story("USR-02a")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-02a Получение пользователя по username")
    public void adminCanGetUser() {
        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        UserResponse created = adminSteps.createUser(request);
        registerUserForCleanup(request);

        UserResponse fromServer = adminSteps.getUser(request.getUsername());

        SoftAssertions softly = new SoftAssertions();
        softly.assertThat(fromServer.getUsername()).as("username из GET").isEqualTo(request.getUsername());
        softly.assertThat(fromServer.getId()).as("id из GET совпадает с созданным").isEqualTo(created.getId());
    }

    @Test
    @Tag("P1")
    @Story("USR-02c")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-02c Удаление пользователя, после удаления GET возвращает 404")
    void adminCanDeleteUser() {
        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);

        adminSteps.createUser(request);
        adminSteps.deleteUser(request);

        adminSteps.checkUserNotFound(request.getUsername());
    }

    @Test
    @Tag("P1")
    @Story("USR-02b")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("USR-02b Изменение имени пользователя")
    void adminCanUpdateUserName() {
        String newName = RandomModelGenerator.generate(UpdateUserNameRequest.class).getName();

        CreateUserRequest request = RandomModelGenerator.generate(CreateUserRequest.class);
        adminSteps.createUser(request);
        registerUserForCleanup(request);

        String updatedValue = adminSteps.updateUserField(request.getUsername(), "name", newName);

        UserResponse fromServer = adminSteps.getUser(request.getUsername());

        SoftAssertions softly = new SoftAssertions();
        softly.assertThat(updatedValue).as("ответ PUT").isEqualTo(newName);
        softly.assertThat(fromServer.getName()).as("name после изменения").isEqualTo(newName);
        softly.assertAll();
    }
}
