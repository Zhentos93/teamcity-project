package teamcity.ui.elements;

import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byText;

public class AgentRow {

    private final SelenideElement root;

    public AgentRow(SelenideElement root) {
        this.root = root;
    }

    public void shouldHaveStatus(String expectedStatus) {
        root.find(byText(expectedStatus)).shouldBe(visible);
    }

    public void clickName() {
        root.find("a[href^='/agent/']").click();
    }
}
