package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;
import teamcity.ui.elements.ParametersTable;
import teamcity.ui.elements.TriggerDialog;

import static com.codeborne.selenide.Selenide.$;

/**
 * Вкладка Triggers.
 */
public class TriggersPage extends BuildSettingsTabPage<TriggersPage> {
    private final SelenideElement addTriggerButton = $("a.btn[onclick*='EditTriggersDialog.showAddDialog']");
    private final ParametersTable triggersTable = new ParametersTable($("#buildTriggersTable"));

    @Override
    public String url() {
        return "/admin/editTriggers.html";
    }

    @Override
    public TriggersPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: Triggers", () -> {
            addTriggerButton.shouldBe(Condition.visible);
            return this;
        });
    }

    public TriggerDialog addTrigger() {
        return Allure.step("Открыть окно добавления триггера", () -> {
            addTriggerButton.click();
            return new TriggerDialog();
        });
    }

    // в списке есть триггер с таким названием (например "VCS Trigger")
    public TriggersPage checkTriggerInList(String triggerName) {
        return Allure.step("Проверить наличие триггера в списке", () -> {
            triggersTable.rowWithText(triggerName).shouldBe(Condition.visible);
            return this;
        });
    }
}
