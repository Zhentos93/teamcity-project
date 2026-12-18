package teamcity.ui.elements;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;
import teamcity.ui.pages.TriggersPage;

import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.page;

/**
 * Окно «Add New Trigger».
 */
public class TriggerDialog extends BaseElement {
    public static final String VCS_TRIGGER = "VCS Trigger";

    // поле выбора триггера: настоящий <select> скрыт плагином ufd, пользователь кликает по его полю
    private final SelenideElement triggerSelect = $("[id='-ufd-teamcity-ui-triggerNameSelector']");
    // выпадающий список ufd рисуется не внутри окна, а в конце страницы (#ufd-container)
    private final SelenideElement triggerList = $(".list-wrapper-ufd-teamcity-ui-triggerNameSelector");

    public TriggerDialog() {
        super($("#editTriggerDialog"));
    }

    public TriggerDialog chooseVcsTrigger() {
        return Allure.step("Выбрать VCS Trigger", () -> {
            element.shouldBe(Condition.visible);
            triggerSelect.click();
            triggerList.find("li.option[data-title='" + VCS_TRIGGER + "']").click();
            // Save доступна (атрибут disabled снят), когда триггер выбран и форма загрузилась
            find("#editTriggerSubmit").shouldBe(Condition.enabled);
            return this;
        });
    }

    public TriggersPage save() {
        return Allure.step("Сохранить триггер", () -> {
            find("#editTriggerSubmit").click();
            element.shouldNotBe(Condition.visible);
            return page(TriggersPage.class);
        });
    }
}
