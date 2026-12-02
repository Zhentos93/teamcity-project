package teamcity.ui.pages;

import java.time.Duration;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;

public class ProjectsPage extends BasePage<ProjectsPage> {

    public ProjectsPage() {
        super("/favorite/projects?mode=builds", ProjectsPage.class);
    }

    @Override
    public void shouldBeOpened() {
        $(byText("Favorite Projects")).shouldBe(visible, Duration.ofSeconds(15));
    }

    public AgentsPage openAgents() {
        $(byText("Agents")).shouldBe(visible).click();
        return new AgentsPage();
    }
}