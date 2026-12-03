package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

/**
 * Страница конфигурации (вкладка Overview): /buildConfiguration/{id}.
 * Это не страница настроек (/admin/...), поэтому от BuildSettingsTabPage не наследуется.
 * TODO после слияния с devUI: перенести pause()/shouldBePaused() в BuildConfigurationPage и удалить этот класс.
 */
public class BuildConfigurationOverviewPage extends BasePage<BuildConfigurationOverviewPage> {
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

    @Override
    public BuildConfigurationOverviewPage checkItIsCorrectPage() {
        actionsButton.shouldBe(Condition.visible);
        return this;
    }

    public BuildConfigurationOverviewPage open(String buildTypeId) {
        Selenide.open(url() + buildTypeId);
        return this;
    }

    public BuildConfigurationOverviewPage pause() {
        chooseAction("Pause...");
        pauseDialogSubmit.shouldBe(Condition.visible).click();
        return this;
    }

    // метка «Paused» в блоке статуса конфигурации
    public BuildConfigurationOverviewPage shouldBePaused() {
        pausedBadge.shouldBe(Condition.visible)
                .find("[class*='PausedBadge-module__label']").shouldHave(Condition.exactText("Paused"));
        return this;
    }

    // пункт в меню Actions (список Ring UI): ищем по тексту пункта
    private void chooseAction(String name) {
        actionsButton.click();
        $$("[data-test='ring-list-item-label']").findBy(Condition.exactText(name)).click();
    }
}
