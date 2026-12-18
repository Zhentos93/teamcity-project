package teamcity.ui.elements;

import com.codeborne.selenide.SelenideElement;
import io.qameta.allure.Allure;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byText;

public class AgentRow {

    private final SelenideElement root;

    public AgentRow(SelenideElement root) {
        this.root = root;
    }

    public void shouldHaveStatus(String expectedStatus) {
        Allure.step("Проверить статус агента в строке списка", () -> {
            root.find(byText(expectedStatus)).shouldBe(visible);
        });
    }

    public void clickName() {
        Allure.step("Открыть карточку агента из списка", () -> {
            root.find("a[href^='/agent/']").click();
        });
    }
}
