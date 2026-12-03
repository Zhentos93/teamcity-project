package common.extensions;

import common.annotations.AdminSession;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;
import teamcity.ui.pages.BasePage;

/**
 * Если на тесте есть @AdminSession, входит в браузере под системным админом.
 * Подключено в BaseUITest; настройки браузера к этому моменту уже применены (@BeforeAll в BaseUITest).
 */
public class AdminSessionExtension implements BeforeEachCallback {

    @Override
    public void beforeEach(ExtensionContext context) {
        if (AnnotationSupport.isAnnotated(context.getElement(), AdminSession.class)) {
            BasePage.authAsAdmin();
        }
    }
}
