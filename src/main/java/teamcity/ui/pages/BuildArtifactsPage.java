package teamcity.ui.pages;

import teamcity.ui.support.BrowserFileDownloader;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;

import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

public class BuildArtifactsPage extends BasePage<BuildArtifactsPage> {
    @Override
    public String url() {
        return "/buildConfiguration/";
    }

    @Override
    public BuildArtifactsPage checkItIsCorrectPage() {
        $("[data-test='file-tree-node-heading']").shouldBe(visible, Duration.ofSeconds(30));
        return this;
    }

    public Path downloadArtifact(String name, Path directory) throws IOException {
        checkItIsCorrectPage();
        var link = $$("[data-test='file-tree-node-heading'] a")
                .findBy(exactText(name))
                .shouldBe(visible);
        return BrowserFileDownloader.download(link, name, directory);
    }
}
