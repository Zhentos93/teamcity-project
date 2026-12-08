package teamcity.ui;

import io.qameta.allure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import teamcity.api.annotations.WithBuildType;
import teamcity.api.annotations.WithProject;
import teamcity.api.annotations.WithUser;
import teamcity.api.generators.RandomModelGenerator;
import teamcity.api.models.*;
import teamcity.api.models.ui.LoginMessage;
import teamcity.api.steps.UserSteps;
import teamcity.ui.components.Header;
import teamcity.ui.pages.*;

import io.qameta.allure.Epic;
import io.qameta.allure.Owner;

@Epic("TeamCity On-Premises")
@Feature("Users and access")
@Owner("Виктория")
public class UserAndAccessUiTest extends BaseUITest {
    @Test
    @WithUser
    @Tag("P0")
    @Story("UI-USR-01")
    @Severity(SeverityLevel.BLOCKER)
    @DisplayName("UI-USR-01 Вход с правильным логином и паролем")
    void userCanLogin(CreateUserRequest user) {
        new LoginPage().open()
                .checkItIsCorrectPage()
                .enterUsername(user.getUsername())
                .enterPassword(user.getPassword())
                .clickLogInButton()
                .checkItIsCorrectPage();
    }

    @Test
    @WithUser
    @Tag("P0")
    @Story("UI-USR-02")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("UI-USR-02 Вход с неверным паролем показывает ошибку")
    void userCannotLoginWithWrongPassword(CreateUserRequest user) {
        new LoginPage().open().checkItIsCorrectPage()
                .enterUsername(user.getUsername())
                .enterPassword(user.getPassword() + "x")
                .clickLogInButtonExpectingError()
                .checkErrorMessageIs(LoginMessage.INCORRECT_USERNAME_OR_PASSWORD)
                .checkItIsCorrectPage();
    }

    @Test
    @WithUser
    @Tag("P2")
    @Story("UI-USR-03")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("UI-USR-03 Выход из системы через меню пользователя")
    void userCanLogout(CreateUserRequest user) {
        new LoginPage().open().checkItIsCorrectPage()
                .enterUsername(user.getUsername())
                .enterPassword(user.getPassword())
                .clickLogInButton()
                .checkItIsCorrectPage()
                .header()
                .openUserMenu()
                .clickLogOut()
                .checkItIsCorrectPage()
                .getPage(ProjectsPage.class).openExpecting(LoginPage.class)
                .checkItIsCorrectPage();
    }

    @Test
    @WithUser(role = Role.SYSTEM_ADMIN)
    @Tag("P1")
    @Story("UI-USR-04")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("UI-USR-04 Администратор создаёт пользователя через Administration → Users")
    void adminCanCreateUserViaUi(CreateUserRequest admin) {
        CreateUserRequest newUser = RandomModelGenerator.generate(CreateUserRequest.class);
        adminSteps.registerUserForCleanup(newUser);

        new LoginPage().open().checkItIsCorrectPage()
                .enterUsername(admin.getUsername())
                .enterPassword(admin.getPassword())
                .clickLogInButton()
                .checkItIsCorrectPage()
                .getPage(UsersPage.class).open()
                .checkItIsCorrectPage()
                .clickCreateUserAccount()
                .checkItIsCorrectPage()
                .enterUsername(newUser.getUsername())
                .enterPassword(newUser.getPassword())
                .confirmPassword(newUser.getPassword())
                .clickCreateUser()
                .getPage(UsersPage.class).open()
                .checkItIsCorrectPage()
                .checkUserIsInList(newUser.getUsername());

        UserResponse createdUser = adminSteps.getUser(newUser.getUsername());
        softly.assertThat(createdUser.getUsername()).isEqualTo(newUser.getUsername());
    }

    @Test
    @WithProject
    @WithBuildType
    @WithUser(role = Role.PROJECT_VIEWER)
    @Tag("P1")
    @Story("UI-USR-05")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("UI-USR-05 Пользователь с ролью Project viewer не видит кнопок Run и Edit")
    void projectViewerCannotRunOrEditBuild(BuildTypeResponse buildType,
                                           CreateUserRequest viewer) {
        new LoginPage().open().checkItIsCorrectPage()
                .enterUsername(viewer.getUsername())
                .enterPassword(viewer.getPassword())
                .clickLogInButton()
                .checkItIsCorrectPage()
                .getPage(BuildConfigurationPage.class).open(buildType.getId())
                .checkItIsCorrectPage()
                .checkBuildTypeNameIs(buildType.getName())
                .checkRunButtonIsNotShown()
                .checkEditSettingsIsNotShown();
    }


    @Test
    @WithUser
    @Tag("P2")
    @Story("UI-USR-06")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("UI-USR-06 Пользователь создаёт access token в профиле")
    void userCanCreateAccessTokenViaUi(CreateUserRequest user) {
        TokenRequest token = RandomModelGenerator.generate(TokenRequest.class);

        new LoginPage().open().checkItIsCorrectPage()
                .enterUsername(user.getUsername())
                .enterPassword(user.getPassword())
                .clickLogInButton()
                .checkItIsCorrectPage()
                .getPage(AccessTokensPage.class).open()
                .checkItIsCorrectPage()
                .clickCreateAccessToken()
                .enterTokenName(token.getName())
                .clickCreate()
                .checkTokenIsCreated();

        new UserSteps().deleteToken(user, token.getName());
    }
}
