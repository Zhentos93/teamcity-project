package teamcity.ui;

import org.junit.jupiter.api.Test;
import teamcity.api.configs.Config;
import teamcity.ui.pages.LoginPage;
import teamcity.ui.pages.ProjectsPage;

class LoginTest extends BaseUiTest {

    @Test
    void adminCanLogIn() {
        new LoginPage().open().loginAs(Config.adminUsername(), Config.adminPassword());

        new ProjectsPage().shouldBeOpened();
    }
}