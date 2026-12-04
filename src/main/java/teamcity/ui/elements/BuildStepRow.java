package teamcity.ui.elements;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;

/**
 * Строка таблицы шагов на вкладке Build Steps: номер, название, описание параметров.
 */
public class BuildStepRow extends BaseElement {

    public BuildStepRow(SelenideElement element) {
        super(element);
    }

    public BuildStepRow shouldBeVisible() {
        element.shouldBe(Condition.visible);
        return this;
    }

    // в строке две ячейки с одинаковым описанием (одна скрыта адаптивной вёрсткой),
    // поэтому проверяем видимый текст всей строки: "Custom script: <скрипт>"
    public BuildStepRow checkScript(String script) {
        element.shouldHave(Condition.text("Custom script: " + script));
        return this;
    }
}
