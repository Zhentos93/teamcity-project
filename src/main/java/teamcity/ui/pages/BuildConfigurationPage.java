package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;
import com.codeborne.selenide.WebDriverRunner;
import org.openqa.selenium.StaleElementReferenceException;
import teamcity.ui.support.BuildStatus;

import java.time.Duration;
import java.util.Objects;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

public class BuildConfigurationPage extends BasePage<BuildConfigurationPage> {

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
        return "/buildConfiguration/";
    }

    public BuildConfigurationPage open(String buildTypeId) {
        return Selenide.open(url() + buildTypeId, BuildConfigurationPage.class);
    }

    @Override
    public BuildConfigurationPage checkItIsCorrectPage() {
        pageTitle.shouldBe(Condition.visible);
        return this;
    }

    public BuildConfigurationPage checkBuildTypeNameIs(String name) {
        pageTitle.shouldHave(Condition.text(name));
        return this;
    }

    public BuildConfigurationPage checkRunButtonIsNotShown() {
        runBuildButton.shouldNotBe(Condition.visible);
        return this;
    }

    public BuildConfigurationPage checkEditSettingsIsNotShown() {
        editSettingsLink.shouldNotBe(Condition.visible);
        return this;
    }

    public BuildConfigurationPage runBuild() {
        runBuildButton.click();
        return this;
    }

    public BuildResultsPage runFirstBuildAndOpenResult(String buildTypeId) {
        runBuildButton.shouldBe(Condition.visible).click();
        String resultPath = "/buildConfiguration/" + buildTypeId + "/";
        Selenide.Wait()
                .withTimeout(Duration.ofMinutes(1))
                .ignoring(StaleElementReferenceException.class)
                .withMessage("New build did not appear in UI for " + buildTypeId)
                .until(driver -> driver.getCurrentUrl()
                        .contains(resultPath) || !$$("a[href*='" + resultPath + "']")
                        .filter(Condition.visible)
                        .isEmpty());
        if (!Objects.requireNonNull(WebDriverRunner.url()).contains(resultPath)) {
            $$("a[href*='" + resultPath + "']").findBy(Condition.visible).click();
        }
        return getPage(BuildResultsPage.class).checkItIsCorrectPage();
    }

    public BuildConfigurationPage awaitStatus(BuildStatus status, Duration timeout) {
        buildStatus.shouldHave(Condition.text(status.getLabel()), timeout);
        return this;
    }

    public BuildConfigurationPage awaitFailureReason(Duration timeout) {
        failureReason.shouldHave(Condition.matchText("(?i).*exit code 1.*"), timeout);
        return this;
    }

    public BuildResultsPage openBuild() {
        buildStatusLink.shouldBe(Condition.visible).click();
        return getPage(BuildResultsPage.class);
    }

    public BuildConfigurationPage pause() {
        actionsButton.click();
        $$("[data-test='ring-list-item-label']").findBy(Condition.exactText("Pause...")).click();
        pauseDialogSubmit.shouldBe(Condition.visible).click();
        return this;
    }

    // метка «Paused» в блоке статуса конфигурации
    public BuildConfigurationPage shouldBePaused() {
        pausedBadge.shouldBe(Condition.visible)
                .find("[class*='PausedBadge-module__label']")
                .shouldHave(Condition.exactText("Paused"));
        return this;
    }
}
