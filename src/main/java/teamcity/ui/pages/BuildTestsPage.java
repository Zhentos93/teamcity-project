package teamcity.ui.pages;

import java.time.Duration;
import java.util.Collections;
import java.util.List;

import static com.codeborne.selenide.CollectionCondition.exactTexts;
import static com.codeborne.selenide.CollectionCondition.exactTextsCaseSensitiveInAnyOrder;
import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

public class BuildTestsPage extends BasePage<BuildTestsPage> {
    @Override
    public String url() {
        return "/buildConfiguration/";
    }

    @Override
    public BuildTestsPage checkItIsCorrectPage() {
        $("[data-test-build-tests='all-button']").shouldBe(visible, Duration.ofSeconds(30));
        return this;
    }

    public BuildTestsPage checkPassedTests(String suite, List<String> methods) {
        checkItIsCorrectPage();
        var all = $("[data-test-build-tests='all-button']");
        all.click();
        all.$("span").shouldHave(exactText(String.valueOf(methods.size())));
        $("[data-test-build-tests='passed-button'] span").shouldHave(exactText(String.valueOf(methods.size())));
        $$("[data-test-build-test-name-part='name']").shouldHave(exactTextsCaseSensitiveInAnyOrder(methods));
        int separator = suite.lastIndexOf('.');
        $$("[data-test-build-test-name-part='class']")
                .shouldHave(exactTexts(Collections.nCopies(methods.size(), suite.substring(separator + 1))));
        $$("[data-test-build-test-name-part='package']")
                .shouldHave(exactTexts(Collections.nCopies(methods.size(), suite.substring(0, separator))));
        $$("[data-test-build-test-item='status-text']")
                .shouldHave(exactTexts(Collections.nCopies(methods.size(), "Success")));
        return this;
    }
}
