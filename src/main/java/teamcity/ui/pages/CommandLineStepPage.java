package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.executeJavaScript;
import static teamcity.ui.support.UiTimeouts.PAGE_READY;

/**
 * Форма шага «New Build Step: Command Line».
 */
public class CommandLineStepPage extends BasePage<CommandLineStepPage> {
    private final SelenideElement stepNameInput = $("#buildStepName");
    // поле скрипта - редактор CodeMirror, обычный setValue на скрытый textarea не работает
    private final SelenideElement scriptEditor = $(".codeMirrorWrapper .CodeMirror");
    private final SelenideElement saveButton = $("input[type='submit'][name='submitButton']");

    @Override
    public String url() {
        return "/admin/editRunType.html";
    }

    @Override
    public CommandLineStepPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: форма шага Command Line", () -> {
            stepNameInput.shouldBe(Condition.visible, PAGE_READY);
            return this;
        });
    }

    // Run по умолчанию «Custom script», поэтому достаточно имени и скрипта
    public CommandLineStepPage fill(String stepName, String script) {
        return Allure.step("Заполнить название и скрипт шага Command Line", () -> {
            stepNameInput.setValue(stepName);
            scriptEditor.shouldBe(Condition.visible);
            executeJavaScript("arguments[0].CodeMirror.setValue(arguments[1])", scriptEditor, script);
            return this;
        });
    }

    public BuildStepsPage save() {
        return Allure.step("Сохранить шаг Command Line", () -> {
            saveButton.click();
            return getPage(BuildStepsPage.class);
        });
    }
}
