package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.ElementsCollection;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Selenide.$$;

/**
 * Страница «New Build Step»: выбор типа шага (runner) из списка.
 */
public class NewBuildStepPage extends BasePage<NewBuildStepPage> {
    private static final String COMMAND_LINE = "Command Line";

    // название runner в карточке списка
    private final ElementsCollection runnerNames = $$("[data-test='build-step-selector-summary']");

    @Override
    public String url() {
        return "/admin/editRunType.html";
    }

    @Override
    public NewBuildStepPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: выбор типа шага сборки", () -> {
            runnerNames.first().shouldBe(Condition.visible);
            return this;
        });
    }

    // форма шага под нагрузкой в CI открывается дольше таймаута по умолчанию, поэтому ждём её явно
    public CommandLineStepPage chooseCommandLine() {
        return Allure.step("Выбрать тип шага Command Line", () -> {
            runnerNames.findBy(Condition.exactText(COMMAND_LINE)).click();
            return getPage(CommandLineStepPage.class).checkItIsCorrectPage();
        });
    }
}
