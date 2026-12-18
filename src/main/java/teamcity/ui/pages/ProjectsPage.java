package teamcity.ui.pages;

import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;
import teamcity.ui.components.Header;

import java.time.Duration;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.webdriver;
import static com.codeborne.selenide.WebDriverConditions.urlContaining;

public class ProjectsPage extends BasePage<ProjectsPage> {

    private static final Duration PAGE_TIMEOUT = Duration.ofSeconds(15);

    private final SelenideElement content = $("#main-content-tag");
    private final SelenideElement agentsMenuItem = $(byText("Agents"));

    @Override
    public String url() {
        return "/favorite/projects";
    }

    @Override
    public ProjectsPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: проекты", () -> {
            webdriver().shouldHave(urlContaining(url()), PAGE_TIMEOUT);
            content.shouldBe(visible, PAGE_TIMEOUT);
            return this;
        });
    }

    public AgentsPage openAgents() {
        return Allure.step("Открыть список агентов", () -> {
            agentsMenuItem.shouldBe(visible, PAGE_TIMEOUT).click();
            return new AgentsPage();
        });
    }

    public Header header() {
        return new Header();
    }
}
