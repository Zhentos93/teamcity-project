package teamcity.ui.elements;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;

/**
 * Таблица настроек (table.parametersTable): на вкладках Build Steps и Triggers устроена одинаково.
 */
public class ParametersTable extends BaseElement {

    public ParametersTable(SelenideElement element) {
        super(element);
    }

    // строка, в видимом тексте которой есть text (заголовок таблицы не подходит, он без данных)
    public SelenideElement rowWithText(String text) {
        return element.findAll("tr").findBy(Condition.text(text));
    }
}
