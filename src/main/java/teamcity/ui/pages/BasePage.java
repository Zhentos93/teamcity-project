package teamcity.ui.pages;

import com.codeborne.selenide.Selenide;
import io.qameta.allure.Allure;

public abstract class BasePage<T extends BasePage<T>> {
    public abstract String url();

    public abstract T checkItIsCorrectPage();

    @SuppressWarnings("unchecked")
    public T open() {
        return Allure.step("Открыть страницу TeamCity", () -> {
            return Selenide.open(url(), (Class<T>) this.getClass());
        });
    }

    public <P extends BasePage<P>> P openExpecting(Class<P> pageClass) {
        return Allure.step("Открыть страницу и обработать перенаправление", () -> {
            return Selenide.open(url(), pageClass);
        });
    }

    public <P extends BasePage<P>> P getPage(Class<P> pageClass) {
        return Selenide.page(pageClass);
    }
}
