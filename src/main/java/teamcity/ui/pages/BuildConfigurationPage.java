package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;
import com.codeborne.selenide.WebDriverRunner;
import io.qameta.allure.Allure;
import org.openqa.selenium.StaleElementReferenceException;
import teamcity.ui.support.BuildStatus;

import java.time.Duration;
import java.util.Objects;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;
import static teamcity.ui.support.UiTimeouts.FIRST_BUILD_APPEAR;

public class BuildConfigurationPage extends BasePage<BuildConfigurationPage> {
    public static final String PATH = "/buildConfiguration/";

    private final SelenideElement pageTitle = $("[class*='BuildTypePageHeader-module__heading']");
    private final SelenideElement runBuildButton = $("[data-test='run-build']");
    private final SelenideElement editSettingsLink = $("a[href*='/admin/editBuild.html']");
    private final SelenideElement buildStatus = $("[data-test='build-status']");
    private final SelenideElement failureReason =
            $("[data-test='build-status'] [data-test='middle-ellipsis-searchable']");
    private final SelenideElement buildStatusLink =
            $("[data-test='build-status'] a[data-test~='build-status-link']");
    // кнопка «...» с подсказкой Actions в шапке страницы (на странице есть вторая такая кнопка, поэтому с привязкой к шапке);
    // у CSS-модулей хэш в конце класса меняется, поэтому ищем по его стабильному началу
    private final SelenideElement actionsButton =
            $("[class*='BuildTypePageHeader-module__top'] span[aria-label='Actions'] button");
    // плашка «Paused» с автором паузы и ссылкой Activate
    private final SelenideElement pausedBadge = $("[class*='PausedBadge-module__wrapper']");
    // кнопка Pause в окне «Pause build configuration»
    private final SelenideElement pauseDialogSubmit = $("#PauseSubmitButton");

    @Override
    public String url() {
        return PATH;
    }

    public BuildConfigurationPage open(String buildTypeId) {
        return Allure.step("Открыть конфигурацию сборки", () -> {
            return Selenide.open(url() + buildTypeId, BuildConfigurationPage.class);
        });
    }

    @Override
    public BuildConfigurationPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: конфигурация сборки", () -> {
            pageTitle.shouldBe(Condition.visible);
            return this;
        });
    }

    public BuildConfigurationPage checkBuildTypeNameIs(String name) {
        return Allure.step("Проверить название конфигурации сборки", () -> {
            pageTitle.shouldHave(Condition.text(name));
            return this;
        });
    }

    public BuildConfigurationPage checkRunButtonIsNotShown() {
        return Allure.step("Проверить отсутствие кнопки Run", () -> {
            runBuildButton.shouldNotBe(Condition.visible);
            return this;
        });
    }

    public BuildConfigurationPage checkEditSettingsIsNotShown() {
        return Allure.step("Проверить отсутствие кнопки Edit", () -> {
            editSettingsLink.shouldNotBe(Condition.visible);
            return this;
        });
    }

    public BuildConfigurationPage runBuild() {
        return Allure.step("Запустить сборку", () -> {
            runBuildButton.click();
            return this;
        });
    }

    public BuildResultsPage runFirstBuildAndOpenResult(String buildTypeId) {
        return Allure.step("Запустить первую сборку и открыть её результаты", () -> {
            runBuild();
            String resultPath = PATH + buildTypeId + "/";
            Selenide.Wait()
                    .withTimeout(FIRST_BUILD_APPEAR)
                    .ignoring(StaleElementReferenceException.class)
                    .withMessage("New build did not appear in UI for " + buildTypeId)
                    .until(driver -> driver.getCurrentUrl().contains(resultPath)
                            || !$$("a[href*='" + resultPath + "']").filter(Condition.visible).isEmpty());
            if (!Objects.requireNonNull(WebDriverRunner.url()).contains(resultPath)) {
                $$("a[href*='" + resultPath + "']").findBy(Condition.visible).click();
            }
            return getPage(BuildResultsPage.class).checkItIsCorrectPage();
        });
    }

    public BuildConfigurationPage awaitStatus(BuildStatus status, Duration timeout) {
        return Allure.step("Дождаться ожидаемого статуса сборки в списке", () -> {
            buildStatus.shouldHave(Condition.text(status.getLabel()), timeout);
            return this;
        });
    }

    public BuildConfigurationPage awaitFailureReason(Duration timeout) {
        return Allure.step("Дождаться причины падения сборки", () -> {
            failureReason.shouldHave(Condition.matchText("(?i).*exit code 1.*"), timeout);
            return this;
        });
    }

    public BuildResultsPage openBuild() {
        return Allure.step("Открыть результаты сборки из списка", () -> {
            buildStatusLink.shouldBe(Condition.visible).click();
            return getPage(BuildResultsPage.class);
        });
    }

    public BuildConfigurationPage pause() {
        return Allure.step("Приостановить конфигурацию сборки", () -> {
            actionsButton.click();
            $$("[data-test='ring-list-item-label']").findBy(Condition.exactText("Pause...")).click();
            pauseDialogSubmit.shouldBe(Condition.visible).click();
            return this;
        });
    }

    // метка «Paused» в блоке статуса конфигурации
    public BuildConfigurationPage shouldBePaused() {
        return Allure.step("Проверить метку Paused у конфигурации сборки", () -> {
            pausedBadge.shouldBe(Condition.visible)
                    .find("[class*='PausedBadge-module__label']")
                    .shouldHave(Condition.exactText("Paused"));
            return this;
        });
    }
}
