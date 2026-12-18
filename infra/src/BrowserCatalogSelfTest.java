import com.sun.net.httpserver.HttpServer; // Проверяем жизненный цикл WebDriver через настоящий локальный HTTP.
import java.net.InetSocketAddress; // Заглушка использует свободный loopback-порт.
import java.nio.charset.StandardCharsets; // WebDriver передаёт JSON в UTF-8.
import java.util.List; // Наборы браузеров проверяются как внешний контракт выбора.
import java.util.Map; // Эмулируем ответ настоящего Selenium Server.
import java.util.concurrent.atomic.AtomicInteger; // Учитываем реальное закрытие ошибочной сессии.
import org.openqa.selenium.ImmutableCapabilities; // Создаём независимые наблюдаемые ответы браузеров.
final class BrowserCatalogSelfTest { // Самопроверка не запускает Docker и не является продуктовым тестом.
    private BrowserCatalogSelfTest() {} // Запуск предусмотрен из общей инфраструктурной самопроверки.
    static void run() throws Exception { // Проверяем отрицательные случаи до настоящих загрузок образов.
        for (String invalid : List.of("", "firefox", "chrome,chrome", "chrome,edge", "chrome,", "chrome, firefox")) { InfrastructureSelfTest.fails(IllegalArgumentException.class, () -> BrowserCatalog.selected(invalid)); } // Опечатки и отсутствие bootstrap-браузера не принимаются.
        var all = BrowserCatalog.selected("firefox,chrome"); // Входной порядок не должен менять равномерное распределение.
        var six = BrowserCatalog.sessions(all, 6); // Единый лимит распределяется по кругу.
        InfrastructureSelfTest.require(six.size() == 6 && all.stream().allMatch(browser -> six.stream().filter(browser::equals).count() == 3), "Неверно распределены шесть смешанных сессий"); // Контракт требует по три сессии Chrome и Firefox.
        InfrastructureSelfTest.require(BrowserCatalog.configuration(BrowserCatalog.selected("chrome")).keySet().equals(java.util.Set.of("chrome")), "Неявно включены дополнительные браузеры"); // Базовый запуск не требует загрузки Firefox.
        Map<?, ?> chromeEntry = (Map<?, ?>) BrowserCatalog.configuration(List.of(BrowserCatalog.CHROME)).get("chrome"); Map<?, ?> versions = (Map<?, ?>) chromeEntry.get("versions"); Map<?, ?> chromeProfile = (Map<?, ?>) versions.get(BrowserCatalog.CHROME.version()); // Проверяем совместимость маршрута Selenoid и регистрации Grid.
        InfrastructureSelfTest.require(((List<?>) chromeProfile.get("env")).contains("SE_NODE_BROWSER_VERSION=" + BrowserCatalog.CHROME.version()), "Grid зарегистрирует сокращённую версию и отклонит точный запрос"); // Реальный образ по умолчанию объявляет только major.minor.
        Map<?, ?> firefox = (Map<?, ?>) BrowserCatalog.options(BrowserCatalog.FIREFOX).asMap(); // Изучаем запрос, который будет передан драйверу.
        InfrastructureSelfTest.require(firefox.containsKey("moz:firefoxOptions") && !firefox.containsKey("goog:chromeOptions"), "Firefox получил настройки Chrome"); // Chromium-флаги не должны ломать GeckoDriver.
        BrowserCatalog.verify(BrowserCatalog.FIREFOX, new ImmutableCapabilities("browserName", "firefox", "browserVersion", "162.0"), "Firefox/162.0"); // Действительный ответ GeckoDriver допускается.
        InfrastructureSelfTest.fails(InfraSupport.PermanentFailure.class, () -> BrowserCatalog.verify(BrowserCatalog.FIREFOX, new ImmutableCapabilities("browserName", "firefox", "browserVersion", "161.0"), "Firefox/161.0")); // Предыдущая версия блокирует готовность.
        InfrastructureSelfTest.fails(InfraSupport.PermanentFailure.class, () -> BrowserCatalog.verify(BrowserCatalog.FIREFOX, new ImmutableCapabilities("browserName", "firefox", "browserVersion", "162.0", "moz:geckodriverVersion", "0.36.0"), "Firefox/162.0")); // Правильный браузер с неподходящим драйвером также отклоняется.
        InfrastructureSelfTest.require(!BrowserCatalog.ownedImage("personal/chrome:159") && BrowserCatalog.ownedImage(BrowserCatalog.CHROME.image()), "Очистка принимает посторонний образ"); // Сеть и белый список образов ограничивают удаление.
        AtomicInteger deleted = new AtomicInteger(); // Подтверждаем закрытие сессии при несовпадении версии.
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); // Порт выбирает операционная система.
        server.createContext("/", exchange -> { // Отвечаем на минимальный W3C lifecycle удалённой сессии.
            String path = exchange.getRequestURI().getPath(); String method = exchange.getRequestMethod(); exchange.getRequestBody().readAllBytes(); // Полностью читаем запрос до отправки ответа.
            Object value = Map.of(); // Настройка таймаутов и удаление завершаются успешно.
            if (method.equals("POST") && path.equals("/session")) { value = Map.of("sessionId", "wrong-browser", "capabilities", Map.of("browserName", "chrome", "browserVersion", "128.0")); } // Намеренно возвращаем браузер старого стенда.
            if (path.endsWith("/execute/sync")) { value = "Chrome/128.0"; } // JavaScript также подтверждает несоответствие версии.
            if (method.equals("DELETE")) { deleted.incrementAndGet(); } // Это независимое наблюдение вызова driver.quit.
            byte[] body = InfraSupport.JSON.toJson(Map.of("value", value)).getBytes(StandardCharsets.UTF_8); // Ответ сохраняет типы W3C JSON.
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8"); exchange.sendResponseHeaders(200, body.length); exchange.getResponseBody().write(body); exchange.close(); // Все HTTP-потоки закрываются после ответа.
        }); // Конец заглушки WebDriver.
        server.start(); // Обработчик регистрируется до создания клиентской сессии.
        try { InfrastructureSelfTest.fails(InfraSupport.PermanentFailure.class, () -> TeamCityBootstrap.browser("http://127.0.0.1:" + server.getAddress().getPort(), BrowserCatalog.CHROME, System.currentTimeMillis() + 10_000)); InfrastructureSelfTest.require(deleted.get() == 1, "Ошибочная браузерная сессия осталась открыта"); } // Ошибка проверки версии должна закрывать уже созданную сессию.
        finally { server.stop(0); } // Не оставляем порт после самопроверки.
    } // Конец проверки браузерного контракта.
} // Конец независимой самопроверки каталога.
