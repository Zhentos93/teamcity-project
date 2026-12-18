package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Selenide.$;

public class CreateBuildConfigurationPage extends BasePage<CreateBuildConfigurationPage> {
    // выпадающий список источника (GitHub.com OAuth App, Without repository и т.д.);
    // его текст зависит от подключённых VCS-провайдеров, поэтому ищем по data-атрибуту
    private final SelenideElement repositorySourceSelect = $("button[data-test-vcs-select='true']");
    // пункт списка: у строки id вида "list-4-gtig:provider-WithoutRepository", префикс меняется
    private final SelenideElement withoutRepositoryItem = $("[id$=':provider-WithoutRepository']");
    private final SelenideElement nameInput = $("input[aria-label='Name']");
    // кнопка Create: единственная submit-кнопка в блоке кнопок формы (data-test), текст не нужен
    private final SelenideElement createButton = $("form [data-test='ring-button-set'] button[type='submit']");

    @Override
    public String url() {
        return "/projects/create";
    }

    @Override
    public CreateBuildConfigurationPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: создание конфигурации сборки", () -> {
            repositorySourceSelect.shouldBe(Condition.visible);
            return this;
        });
    }

    // конфигурация без репозитория (в сценарии это «вручную»): имя -> Create, откроются её настройки
    public BuildConfigurationSettingsPage createWithoutRepository(String name) {
        return Allure.step("Создать конфигурацию сборки без репозитория", () -> {
            chooseWithoutRepository();
            nameInput.setValue(name);
            createButton.click();
            return getPage(BuildConfigurationSettingsPage.class);
        });
    }

    // При подключённом GitHub поле репозитория само раскрывает свой список подсказок ("Loading repositories..."),
    // причём в неизвестный момент, и он закрывает список источника, который мы только что открыли.
    // Поэтому открытие списка и клик по пункту делаем одним повторяемым действием:
    // пока пункта нет на экране, открываем список; как только пункт виден, кликаем его.
    private void chooseWithoutRepository() {
        checkItIsCorrectPage();
        Selenide.Wait().until(driver -> {
            if (withoutRepositoryItem.is(Condition.visible)) {
                withoutRepositoryItem.click();
                return true;
            }
            if (!"true".equals(repositorySourceSelect.getAttribute("aria-expanded"))) {
                repositorySourceSelect.click();
            }
            return false;
        });
    }
}
