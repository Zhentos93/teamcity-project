package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Selenide.$;

/**
 * Страница настроек конфигурации (/admin/editBuildType...).
 * Не путать с BuildConfigurationPage: это страница самой конфигурации (/buildConfiguration/{id}).
 */
public class BuildConfigurationSettingsPage extends BasePage<BuildConfigurationSettingsPage> {
    // заголовок страницы настроек: блок конфигурации с id в data-атрибуте; внутри ссылка с названием
    private final SelenideElement buildTypeTitle = $("#restPageTitle [data-buildtypeid]");

    // настройки конфигурации открываются на разных вкладках (после создания - Version Control),
    // id передаётся в query (?id=buildType:...), поэтому url() - общая часть пути страниц настроек
    @Override
    public String url() {
        return "/admin/editBuildType";
    }

    @Override
    public BuildConfigurationSettingsPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: настройки конфигурации сборки", () -> {
            buildTypeTitle.shouldBe(Condition.visible);
            return this;
        });
    }

    public BuildConfigurationSettingsPage checkName(String name) {
        return Allure.step("Проверить имя конфигурации в настройках", () -> {
            buildTypeTitle.find("a").shouldHave(Condition.exactText(name));
            return this;
        });
    }

    // id конфигурации: в data-buildtypeid, например Qa1ProjectAtuu7869_id
    public String getBuildTypeId() {
        return Allure.step("Прочитать ID конфигурации сборки из интерфейса", () -> {
            return buildTypeTitle.shouldBe(Condition.visible).getAttribute("data-buildtypeid");
        });
    }
}
