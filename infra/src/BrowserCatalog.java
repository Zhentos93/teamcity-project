import java.util.ArrayList; // Проверяемые сессии распределяются по выбранным браузерам.
import java.util.LinkedHashMap; // Каталог и диагностические поля имеют устойчивый порядок.
import java.util.List; // Выбор браузеров сохраняется в состоянии стенда.
import java.util.Map; // Генератор выпускает валидный browsers.json без комментариев.
import java.util.Set; // Белый список ограничивает конфигурацию и очистку.
import org.openqa.selenium.Capabilities; // Проверяем фактический ответ удалённого драйвера.
import org.openqa.selenium.MutableCapabilities; // Firefox и Chromium требуют разных настроек.
import org.openqa.selenium.chrome.ChromeOptions; // Chrome получает собственные настройки запуска.
import org.openqa.selenium.firefox.FirefoxOptions; // Аргументы Chrome не передаются GeckoDriver.
import org.openqa.selenium.remote.RemoteWebDriver; // Читаем фактические данные удалённой сессии.
final class BrowserCatalog { // Единственный источник браузерных версий для запуска и проверки.
    record Browser(String name, String version, String driver, String image, String path, long budgetGiB) {} // Версии браузера и его драйвера закреплены отдельно.
    static final Browser CHROME = new Browser("chrome", "159.0.8154.58", "159.0.8154.59", "selenium/standalone-chrome:159.0.8154.58-chromedriver-159.0.8154.59-grid-4.55.0-20261212", "/wd/hub", 8); // Полный тег фиксирует браузер, драйвер и Grid.
    static final Browser FIREFOX = new Browser("firefox", "162.0", "0.37.1", "selenium/standalone-firefox:162.0-geckodriver-0.37.1-grid-4.55.0-20261212", "/wd/hub", 8); // GeckoDriver поставляется внутри официального образа.
    static final List<Browser> ALL = List.of(CHROME, FIREFOX); // Порядок используется также в смешанной проверке.
    private BrowserCatalog() {} // Каталог не содержит изменяемого глобального состояния.
    static List<Browser> selected(String value) { // Ошибки выбора обнаруживаются до загрузки образов.
        List<String> names = List.of(value.split(",", -1)); // Пустая запись и лишняя запятая не теряются.
        if (!names.contains("chrome") || names.size() != Set.copyOf(names).size() || names.stream().anyMatch(name -> ALL.stream().noneMatch(browser -> browser.name().equals(name)))) { throw new IllegalArgumentException("TESTOPS_BROWSERS: укажите chrome и при необходимости firefox без повторов и пробелов"); } // Chrome обязателен для bootstrap.
        return ALL.stream().filter(browser -> names.contains(browser.name())).toList(); // Нормализуем порядок независимо от ввода пользователя.
    } // Конец проверки набора браузеров.
    static List<Browser> sessions(List<Browser> selected, int count) { // Общий лимит не умножается на количество браузеров.
        Environment.parallelism(Integer.toString(count)); // Принимаются только значения от одного до шести.
        List<Browser> result = new ArrayList<>(); // Одна запись соответствует одной реальной сессии.
        for (int index = 0; index < count; index++) { result.add(selected.get(index % selected.size())); } // Для шести сессий двух браузеров получаем по три каждого.
        return List.copyOf(result); // Вызывающая сторона не меняет план проверки после запуска.
    } // Конец распределения сессий.
    static Map<String, Object> configuration(List<Browser> browsers) { // Генерация JSON отделена от операций Docker.
        Map<String, Object> result = new LinkedHashMap<>(); // Только явно включённые браузеры попадают в Selenoid.
        for (Browser browser : browsers) { // Каждый драйвер получает собственное имя и версию.
            Map<String, Object> profile = new LinkedHashMap<>(); // Поля соответствуют формату Selenoid 1.11.3.
            profile.put("image", browser.image()); profile.put("port", "4444"); profile.put("path", browser.path()); // Официальные Selenium Server используют маршрут /wd/hub.
            profile.put("shmSize", 2L * Environment.GIB); // Общая память браузера ограничена двумя ГиБ и расходуется по потребности.
            profile.put("tmpfs", Map.of("/tmp", "size=512m")); // Временные файлы исчезают с браузерным контейнером.
            profile.put("env", List.of("SE_NODE_MAX_SESSIONS=1", "SE_NODE_BROWSER_VERSION=" + browser.version(), "SE_NODE_OVERRIDE_MAX_SESSIONS=false", "SE_NODE_SESSION_TIMEOUT=900", "SE_VNC_NO_PASSWORD=true", "SE_SCREEN_WIDTH=1920", "SE_SCREEN_HEIGHT=1080", "SE_SCREEN_DEPTH=24")); // Grid регистрирует полную версию вместо 159.0; один контейнер обслуживает одну сессию, VNC доступен в своей сети.
            result.put(browser.name(), Map.of("default", browser.version(), "versions", Map.of(browser.version(), profile))); // Старые версии не остаются неявным резервным вариантом.
        } // Конец формирования профилей.
        return result; // Сериализацию и маскирование выполняет InfraSupport.
    } // Конец генератора конфигурации.
    static MutableCapabilities options(Browser browser) { // Используется только инфраструктурными проверками, не меняет тесты Хавы.
        MutableCapabilities options; // Выбираем тип настроек по настоящему браузеру.
        if (browser.equals(FIREFOX)) { options = new FirefoxOptions(); } else { // Firefox запускается без chromium-флагов.
            ChromeOptions chrome = new ChromeOptions(); chrome.addArguments("--no-sandbox", "--window-size=1440,1000"); // Контейнерный Chrome использует предсказуемое окно.
            options = chrome; // Аргументы Chrome не передаются Firefox.
        } // Конец выбора браузерных настроек.
        Map<String, Object> routing = new LinkedHashMap<>(); routing.put("name", "TestOps " + browser.name()); routing.put("sessionTimeout", "15m"); routing.put("enableVNC", true); routing.put("enableLog", true); // Сессии доступны для наблюдения и диагностики.
        options.setCapability("browserVersion", browser.version()); // Selenoid выбирает закреплённую версию выбранного браузера.
        options.setCapability("selenoid:options", routing); // Возможности менеджера отделены от возможностей самого браузера.
        return options; // Объект не переиспользуется между потоками или сессиями.
    } // Конец создания настроек.
    static Map<String, Object> observe(Browser expected, RemoteWebDriver driver) { // Браузер сообщает версию через стандартные capabilities.
        return verify(expected, driver.getCapabilities(), String.valueOf(driver.executeScript("return navigator.userAgent"))); // Сверяем ответ настоящей сессии с закреплённым контрактом.
    } // Конец наблюдения фактического браузера.
    static Map<String, Object> verify(Browser expected, Capabilities actual, String userAgent) { // Имя профиля не заменяет проверку фактического браузера.
        String version = actual.getBrowserVersion(); String name = actual.getBrowserName(); // Эти значения получены из ответа WebDriver.
        if (!expected.name().equals(name) || !expected.version().equals(version)) { throw new InfraSupport.PermanentFailure("Ожидался " + expected.name() + " " + expected.version() + ", WebDriver вернул " + name + " " + version + "; User-Agent=" + userAgent); } // Другая версия или браузер блокируют readiness.
        Object driverVersion = actual.getCapability("moz:geckodriverVersion"); // GeckoDriver сообщает свою версию отдельным полем W3C.
        Object chrome = actual.getCapability("chrome"); // ChromeDriver возвращает версию во вложенных capabilities.
        if (chrome instanceof Map<?, ?> data && data.get("chromedriverVersion") != null) { driverVersion = data.get("chromedriverVersion"); } // Читаем только данные поддерживаемого драйвера Chrome.
        if (driverVersion != null && !java.util.regex.Pattern.compile("^" + java.util.regex.Pattern.quote(expected.driver()) + "(?:[ (]|$)").matcher(String.valueOf(driverVersion)).find()) { throw new InfraSupport.PermanentFailure("Неожиданный драйвер " + expected.name() + ": " + driverVersion + ", ожидался " + expected.driver()); } // Несовместимый сообщённый драйвер не скрывается названием образа.
        Map<String, Object> result = new LinkedHashMap<>(); result.put("browser", expected.name()); result.put("expectedVersion", expected.version()); result.put("actualBrowserName", name); result.put("actualVersion", version); result.put("expectedDriver", expected.driver()); result.put("image", expected.image()); result.put("userAgent", userAgent); // Ожидания явно отделены от наблюдаемых значений.
        for (String key : List.of("chrome", "moz:geckodriverVersion")) { Object value = actual.getCapability(key); if (value != null) { result.put(key, value); } } // Сохраняем сообщённую драйвером версию.
        return result; // Данные проходят общий безопасный JSON-публикатор.
    } // Конец проверки фактической версии.
    static boolean ownedImage(String image) { // Список нужен для удаления остатков в сети собственного стенда.
        return ALL.stream().anyMatch(browser -> browser.image().equals(image)) || Set.of("teamcityproject-browser:128.0", "selenoid/vnc:chrome_128.0").contains(image); // Учитываем также контейнеры прежней конфигурации при переходе.
    } // Конец проверки известного браузерного образа.
} // Конец единого каталога браузеров.
