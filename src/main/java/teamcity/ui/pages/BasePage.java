package teamcity.ui.pages;

import com.codeborne.selenide.Selenide;
import lombok.Getter;

@Getter
public abstract class BasePage<T extends BasePage> {

    abstract String url();

    public T open() {
        return Selenide.open(url(), (Class<T>) this.getClass());
    }

    public <P extends BasePage> P getPage(Class<P> pageClass) {
        return Selenide.page(pageClass);
    }

    public T refreshPage() {
        Selenide.refresh();
        return (T) this;
    }
}
