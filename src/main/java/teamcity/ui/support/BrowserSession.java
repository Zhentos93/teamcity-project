package teamcity.ui.support;

import com.codeborne.selenide.Selenide;
import io.restassured.specification.RequestSpecification;
import org.openqa.selenium.Cookie;
import teamcity.api.requests.steps.UserSteps;

import static com.codeborne.selenide.WebDriverRunner.getWebDriver;

public final class BrowserSession {
    private BrowserSession() {
    }

    /**
     * Сначала открывает домен TeamCity, затем получает API-сессию пользователя и устанавливает её cookie.
     */
    public static void login(RequestSpecification userSpecification) {
        Selenide.open("/login.html");
        String sessionId = new UserSteps().getSessionId(userSpecification);
        getWebDriver().manage().addCookie(new Cookie.Builder(UserSteps.SESSION_COOKIE, sessionId).path("/").build());
    }
}
