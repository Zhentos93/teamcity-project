package teamcity.ui.pages;

import com.codeborne.selenide.Condition;
import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selenide.$$;
import static teamcity.ui.support.UiTimeouts.PAGE_READY;

/**
 * Страница «New Build Step»: выбор типа шага (runner) из списка.
 */
public class NewBuildStepPage extends BasePage<NewBuildStepPage> {
    private static final String COMMAND_LINE = "Command Line";

    // название runner в карточке списка
    private final ElementsCollection runnerNames = $$("[data-test='build-step-selector-summary']");

    @Override
    public String url() {
        return "/admin/editRunType.html";
    }

    @Override
    public NewBuildStepPage checkItIsCorrectPage() {
        runnerNames.first().shouldBe(Condition.visible);
        return this;
    }

    // клик может потеряться, пока список ещё дорисовывается, поэтому кликаем, пока не откроется форма
    public CommandLineStepPage chooseCommandLine() {
        SelenideElement card = runnerNames.findBy(Condition.exactText(COMMAND_LINE));
        CommandLineStepPage form = getPage(CommandLineStepPage.class);
        Selenide.Wait().withTimeout(PAGE_READY).until(driver -> {
            if (!form.isOpened()) {
                card.click();
            }
            return form.isOpened();
        });
        return form.checkItIsCorrectPage();
    }
}
