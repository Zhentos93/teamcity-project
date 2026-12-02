package teamcity.ui.pages;

import com.codeborne.selenide.Selenide;

public abstract class BasePage<T extends BasePage<T>> {

    private final String path;
    private final Class<T> pageType;

    protected BasePage(String path, Class<T> pageType) {
        this.path = path;
        this.pageType = pageType;
    }

    public final T open() {
        Selenide.open(path);
        shouldBeOpened();
        return pageType.cast(this);
    }

    public abstract void shouldBeOpened();
}