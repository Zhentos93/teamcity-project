package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selenide.$;

/**
 * Страница настроек конфигурации (/admin/editBuildType...).
 */
public class BuildConfigurationPage extends BasePage<BuildConfigurationPage> {
    // заголовок страницы настроек: блок конфигурации с id в data-атрибуте; внутри ссылка с названием
    private final SelenideElement buildTypeTitle = $("#restPageTitle [data-buildtypeid]");

    // настройки конфигурации открываются на разных вкладках (после создания - Version Control),
    // id передаётся в query (?id=buildType:...), поэтому url() - общая часть пути страниц настроек
    @Override
    public String url() {
        return "/admin/editBuildType";
    }

    public BuildConfigurationPage checkName(String name) {
        buildTypeTitle.find("a").shouldHave(Condition.exactText(name));
        return this;
    }

    // id конфигурации: в data-buildtypeid, например Qa1ProjectAtuu7869_id
    public String getBuildTypeId() {
        return buildTypeTitle.shouldBe(Condition.visible).getAttribute("data-buildtypeid");
    }
}
