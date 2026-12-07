package common.extensions;

import com.codeborne.selenide.Selenide;
import common.annotations.AdminSession;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;
import org.openqa.selenium.Cookie;
import teamcity.api.requests.steps.UserSteps;
import teamcity.api.specs.RequestSpecs;

import static com.codeborne.selenide.WebDriverRunner.getWebDriver;

/**
 * Если на тесте есть @AdminSession, входит в браузере под системным админом без формы логина:
 * сессию создаёт REST-запрос, её cookie кладём в браузер.
 * Подключено в BaseUITest; настройки браузера к этому моменту уже применены (@BeforeAll в BaseUITest).
 * Форму логина проверяет отдельный тест через LoginPage.
 */
public class AdminSessionExtension implements BeforeEachCallback {
    // самая лёгкая страница: cookie можно добавить только для уже открытого сайта
    private static final String LIGHT_PAGE = "/login.html";

    @Override
    public void beforeEach(ExtensionContext context) {
        if (AnnotationSupport.isAnnotated(context.getElement(), AdminSession.class)) {
            authAsAdmin();
        }
    }

    /**
     * Открывает страницу TeamCity, получает API-сессию системного администратора и устанавливает её cookie.
     * Страница открывается первой, чтобы браузер находился на домене TeamCity при добавлении cookie.
     */
    private static void authAsAdmin() {
        Selenide.open(LIGHT_PAGE);
        String sessionId = new UserSteps().getSessionId(RequestSpecs.systemAdminSpec());
        getWebDriver()
                .manage()
                .addCookie(new Cookie.Builder(UserSteps.SESSION_COOKIE, sessionId)
                        .path("/")
                        .build());
    }
}
