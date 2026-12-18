package common.extensions;

import common.annotations.AdminSession;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;
import teamcity.api.specs.RequestSpecs;
import teamcity.ui.support.BrowserSession;

/**
 * Если на тесте есть @AdminSession, входит в браузере под системным админом без формы логина:
 * сессию создаёт REST-запрос, её cookie кладём в браузер.
 * Подключено в BaseUITest; настройки браузера к этому моменту уже применены (@BeforeAll в BaseUITest).
 * Форму логина проверяет отдельный тест через LoginPage.
 */
public class AdminSessionExtension implements BeforeEachCallback {
    @Override
    public void beforeEach(ExtensionContext context) {
        if (AnnotationSupport.isAnnotated(context.getElement(), AdminSession.class)) {
            BrowserSession.login(RequestSpecs.systemAdminSpec());
        }
    }
}
