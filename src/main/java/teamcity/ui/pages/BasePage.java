package teamcity.ui.pages;

import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.WebDriverConditions;
import org.openqa.selenium.Cookie;
import teamcity.api.configs.Config;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.steps.UserSteps;

import static com.codeborne.selenide.Selenide.webdriver;
import static com.codeborne.selenide.WebDriverRunner.getWebDriver;

/**
 * Базовая страница. Каждая страница знает свой относительный url (от teamcity.baseUrl),
 * поэтому open() у всех общий. T нужен, чтобы методы возвращали конкретную страницу
 * и тест читался цепочкой: page.open().createBuildConfiguration()...
 */
public abstract class BasePage<T extends BasePage<T>> {

    public abstract String url();

    @SuppressWarnings("unchecked")
    public T open() {
        Selenide.open(url());
        return (T) this;
    }

    // переход на другую страницу: фабричный метод Selenide создаёт объект страницы
    public <P extends BasePage<?>> P getPage(Class<P> pageClass) {
        return Selenide.page(pageClass);
    }

    // браузер находится на этой странице (например, после перехода по кнопке)
    @SuppressWarnings("unchecked")
    public T shouldBeOpened() {
        webdriver().shouldHave(WebDriverConditions.urlContaining(url()));
        return (T) this;
    }

    // предшаг: войти в браузере под системным админом без формы логина:
    // сессию создаёт REST-запрос, её cookie кладём в браузер.
    // Порядок важен: сначала поднимаем браузер (это может занять минуты), и только потом берём сессию,
    // иначе она успевает истечь и тест оказывается на странице логина.
    public static void authAsAdmin() {
        // cookie можно добавить только для уже открытого сайта: открываем самую лёгкую страницу
        Selenide.open(new LoginPage().url());
        String sessionId = new UserSteps().getSessionId(RequestSpecs.systemAdminSpec());
        getWebDriver().manage().addCookie(new Cookie.Builder(UserSteps.SESSION_COOKIE, sessionId).path("/").build());
    }

    // вход через форму логина (запасной вариант, нужен для проверки самой формы)
    public static void authAsAdminViaForm() {
        new LoginPage().open().login(Config.adminUsername(), Config.adminPassword());
    }
}
