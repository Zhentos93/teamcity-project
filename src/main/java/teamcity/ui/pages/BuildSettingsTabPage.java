package teamcity.ui.pages;

import com.codeborne.selenide.Selenide;

/**
 * Вкладка настроек билд-конфигурации (Build Steps, Triggers и т.д.).
 * Все они открываются по адресу {@code <url вкладки>?id=buildType:<id>}.
 * Id не хранится в странице, потому что страницы создаются через getPage() - нужен конструктор без аргументов.
 */
public abstract class BuildSettingsTabPage<T extends BuildSettingsTabPage<T>> extends BasePage<T> {

    @SuppressWarnings("unchecked")
    public T open(String buildTypeId) {
        Selenide.open(url() + "?id=buildType:" + buildTypeId);
        return (T) this;
    }
}
