package teamcity.ui.elements;

import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.SelenideElement;

/**
 * Базовый компонент: часть страницы (строка таблицы, карточка), обёрнутая вокруг одного элемента.
 * Селекторы внутри компонента ищутся от него, а не от всей страницы.
 */
public abstract class BaseElement {
    protected final SelenideElement element;

    protected BaseElement(SelenideElement element) {
        this.element = element;
    }

    protected SelenideElement find(String cssSelector) {
        return element.find(cssSelector);
    }

    protected ElementsCollection findAll(String cssSelector) {
        return element.findAll(cssSelector);
    }
}
