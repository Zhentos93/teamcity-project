package teamcity.ui;

import com.codeborne.selenide.Selenide;
import common.extensions.AdminSessionExtension;
import common.extensions.UiEnvironmentExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import teamcity.api.BaseApiTest;

// Расширения подключены здесь и срабатывают для каждого теста наследников.
// Аннотации на тестах (@AdminSession, @WithProject, @WithBuildType) только метки:
// каждое расширение проверяет, есть ли его метка, и если нет, ничего не делает.
// Порядок важен: окружение -> вход в браузере.
// Данные для сценария готовим через API (@WithProject, @WithBuildType), очистка в BaseApiTest.
@ExtendWith(UiEnvironmentExtension.class)
@ExtendWith(AdminSessionExtension.class)
public abstract class BaseUITest extends BaseApiTest {

    // чистое состояние браузера для каждого теста: иначе остаётся сессия прошлого теста
    @AfterEach
    public void closeBrowser() {
        Selenide.closeWebDriver();
    }
}
