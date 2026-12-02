package teamcity.ui.pages;

import com.codeborne.selenide.Selenide;

public abstract class BasePage<T extends BasePage<T>> {

    public abstract String url();

    public abstract T checkItIsCorrectPage();

    public void shouldBeOpened() {
        checkItIsCorrectPage();
    }

    @SuppressWarnings("unchecked")
    public T open() {
        return Selenide.open(url(), (Class<T>) getClass())
                .checkItIsCorrectPage();
    }

    public <P extends BasePage<P>> P openExpecting(Class<P> pageClass) {
        return Selenide.open(url(), pageClass);
    }

    public <P extends BasePage<P>> P getPage(Class<P> pageClass) {
        return Selenide.page(pageClass);
    }
}