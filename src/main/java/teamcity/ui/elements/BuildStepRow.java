package teamcity.ui.elements;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

/**
 * Строка таблицы шагов на вкладке Build Steps: номер, название, описание параметров.
 */
public class BuildStepRow extends BaseElement {

    public BuildStepRow(SelenideElement element) {
        super(element);
    }

    public BuildStepRow shouldBeVisible() {
        return Allure.step("Проверить видимость шага сборки в таблице", () -> {
            element.shouldBe(Condition.visible);
            return this;
        });
    }

    // в строке две ячейки с одинаковым описанием (одна скрыта адаптивной вёрсткой),
    // поэтому проверяем видимый текст всей строки: "Custom script: <скрипт>"
    public BuildStepRow checkScript(String script) {
        return Allure.step("Проверить скрипт Command Line в строке шага", () -> {
            element.shouldHave(Condition.text("Custom script: " + script));
            return this;
        });
    }
}
