package teamcity.ui.pages;

import io.qameta.allure.Allure;
import teamcity.ui.support.BrowserFileDownloader;

import java.io.IOException;
import java.nio.file.Path;

import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;
import static teamcity.ui.support.UiTimeouts.PAGE_READY;

public class BuildArtifactsPage extends BasePage<BuildArtifactsPage> {
    @Override
    public String url() {
        return BuildConfigurationPage.PATH;
    }

    @Override
    public BuildArtifactsPage checkItIsCorrectPage() {
        return Allure.step("Проверить страницу: Artifacts", () -> {
            $("[data-test='file-tree-node-heading']").shouldBe(visible, PAGE_READY);
            return this;
        });
    }

    public Path downloadArtifact(String name, Path directory) throws IOException {
        return Allure.step("Скачать артефакт сборки через интерфейс", () -> {
            checkItIsCorrectPage();
            var link = $$("[data-test='file-tree-node-heading'] a")
                    .findBy(exactText(name))
                    .shouldBe(visible);
            return BrowserFileDownloader.download(link, name, directory);
        });
    }
}
