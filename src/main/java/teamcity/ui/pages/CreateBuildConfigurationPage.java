package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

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

    // конфигурация без репозитория (в сценарии это «вручную»): имя -> Create, откроются её настройки
    public BuildConfigurationPage createWithoutRepository(String name) {
        openSourceList();
        withoutRepositoryItem.click();
        nameInput.setValue(name);
        createButton.click();
        return getPage(BuildConfigurationPage.class);
    }

    // При подключённом GitHub поле репозитория само раскрывает список подсказок, причём когда они загрузятся -
    // неизвестно. Пока подсказки открыты, клик по списку источника только закрывает их, поэтому кликаем,
    // пока список источника не раскроется (aria-expanded = true).
    private void openSourceList() {
        repositorySourceSelect.shouldBe(Condition.visible);
        Selenide.Wait().until(driver -> {
            if (!isSourceListOpen()) {
                repositorySourceSelect.click();
            }
            return isSourceListOpen();
        });
    }

    private boolean isSourceListOpen() {
        return "true".equals(repositorySourceSelect.getAttribute("aria-expanded"));
    }
}
