import java.net.URI; // Адрес собственного Selenoid передаётся без shell.
import java.nio.file.Files; // Сохранение диагностического снимка при ошибке.
import java.nio.file.Path; // Каталог артефактов текущего запуска.
import java.time.Duration; // Таймауты WebDriver и общий срок настройки.
import java.util.ArrayList; // Реестр созданных инфраструктурных браузеров.
import java.util.List; // Найденные элементы мастера настройки.
import java.util.Locale; // Сопоставление названий этапов независимо от регистра.
import java.util.Map; // Возможности Chrome и параметры Selenoid.
import org.openqa.selenium.By; // Локаторы ограничены страницами первоначальной настройки.
import org.openqa.selenium.JavascriptExecutor; // Очистка паролей перед диагностическим снимком.
import org.openqa.selenium.OutputType; // Получение PNG без неочищенного временного файла.
import org.openqa.selenium.WebDriverException; // Временные ошибки перезагрузки мастера.
import org.openqa.selenium.WebElement; // Поля и кнопки TeamCity.
import org.openqa.selenium.chrome.ChromeOptions; // Настройки согласованного Chrome.
import org.openqa.selenium.remote.RemoteWebDriver; // Браузер создаётся в Docker через свой Selenoid.
import org.openqa.selenium.remote.http.ClientConfig; // Ограничение соединения и команд Selenium.
import org.openqa.selenium.support.ui.Select; // Выбор встроенной БД в мастере настройки.
final class TeamCityBootstrap { // Эта программа не является регрессионным JUnit-тестом.
    private TeamCityBootstrap() {} // Класс содержит только операции инфраструктурной подготовки.
    static RemoteWebDriver browser(String remote, long deadline) throws Exception { // Создаёт реальную сессию согласованной версии Chrome.
        long remaining = deadline - System.currentTimeMillis(); // Оставшийся бюджет нельзя продлевать отдельной сессией.
        if (remaining <= 0) { throw new IllegalStateException("Истёк общий deadline до создания Chrome"); } // Не начинаем новую операцию после срока.
        Duration timeout = Duration.ofMillis(Math.min(60_000, remaining)); // Создание и команды ограничены минутой или остатком срока.
        ChromeOptions options = new ChromeOptions(); // Chrome запускается в контейнере с собственной файловой системой.
        options.setBrowserVersion("128.0"); // Версия должна существовать в сгенерированном browsers.json.
        options.addArguments("--no-sandbox", "--window-size=1440,1000"); // Контейнерный Chrome использует предсказуемое окно.
        options.setCapability("selenoid:options", Map.of("name", "TestOps environment verification", "sessionTimeout", "15m")); // Первые сессии остаются живы во время медленного создания остальных, но имеют конечный срок.
        ClientConfig config = ClientConfig.defaultConfig().connectionTimeout(Duration.ofSeconds(10)).readTimeout(timeout); // Не используем неограниченные стандартные ожидания Selenium.
        RemoteWebDriver driver = (RemoteWebDriver) RemoteWebDriver.builder().address(URI.create(remote)).config(config).oneOf(options).build(); // Современный API Selenium создаёт сессию только в своём Selenoid.
        try { driver.manage().timeouts().pageLoadTimeout(timeout).scriptTimeout(Duration.ofSeconds(10)); return driver; } // Навигация также ограничена оставшимся сроком.
        catch (RuntimeException failure) { try { driver.quit(); } catch (Exception close) { failure.addSuppressed(close); } throw failure; } // Ошибка настройки таймаутов не оставляет уже созданный браузер.
    } // Конец создания браузера.
    static WebElement visible(RemoteWebDriver driver, String selector) { // Возвращает первый доступный элемент, не используя длительные implicit waits.
        return driver.findElements(By.cssSelector(selector)).stream().filter(WebElement::isDisplayed).findFirst().orElse(null); // Отсутствие элемента позволяет определить другой этап мастера.
    } // Конец поиска видимого элемента.
    static boolean clickContinue(RemoteWebDriver driver) { // Кнопки разрешены только внутри собственного мастера установки.
        for (String selector : List.of("#proceedButton", "#continueButton", "#createAdminButton", "input[type=submit]", "button[type=submit]")) { // Приоритет явный: CSS-список сам по себе использует порядок DOM и мог выбрать Restore.
            for (WebElement button : driver.findElements(By.cssSelector(selector))) { // Изучаем кнопки только текущей страницы.
                String caption = (button.getText() + " " + button.getAttribute("value")).toLowerCase(Locale.ROOT); // Учитываем и button, и input.
                if (button.isDisplayed() && button.isEnabled() && !caption.contains("restore") && !caption.contains("cancel")) { button.click(); return true; } // Восстановление личной БД и отмена никогда не выбираются.
            } // Конец перебора кнопок одного типа.
        } // Конец перебора приоритетных локаторов.
        return false; // Во время загрузки следующего этапа кнопки может ещё не быть.
    } // Конец перехода мастера.
    static void configure(String base, String remote, Path artifacts, long deadline) throws Exception { // Настройка выполняется только для свежего или уже собственного сервера.
        try { var existing = InfraSupport.request(base, "/healthCheck/ready", "GET", null, false); if (existing.statusCode() == 200 && InfraSupport.request(base, "/app/rest/server", "GET", null, true).statusCode() == 200) { return; } } catch (InfraSupport.PermanentFailure ignored) { /* Мастер создания первого администратора ещё может быть доступен. */ } catch (java.io.IOException ignored) { /* Сервер ещё может запускаться. */ } // Готовый сервер не проходит настройку повторно.
        InfraSupport.await("доступность первоначальной страницы TeamCity", deadline, () -> { var page = InfraSupport.request(base, "/", "GET", null, false); return page.statusCode() < 500 || (page.statusCode() == 503 && page.body().contains("Stage:")); }); // Мастер первого запуска штатно возвращает 503 до настройки.
        RemoteWebDriver driver = browser(remote, deadline); // Мастер открывается из той же сети, где будут работать тестовые браузеры.
        Exception originalFailure = null; // Ошибка закрытия не должна скрывать причину отказа мастера.
        try { // Любая ошибка настройки должна оставить снимок и закрыть Chrome.
            driver.get("http://teamcity:8111"); // localhost внутри браузера относится к контейнеру браузера.
            String lastStage = ""; // Сообщаем смену этапа один раз, не засоряя лог каждым опросом.
            while (System.currentTimeMillis() < deadline) { // Все страницы мастера делят общий срок.
                try { // Перезагрузка после нажатия кнопки может временно скрыть элементы.
                    String stage = "ожидание инициализации"; // Без известного элемента продолжаем ограниченный опрос.
                    List<WebElement> passwords = driver.findElements(By.cssSelector("input[type=password]")).stream().filter(WebElement::isDisplayed).toList(); // Два пароля отличают создание администратора от формы входа.
                    WebElement username = visible(driver, "#username, #input_teamcityUsername, input[name=username], input[name=teamcityUsername]"); // Имена полей мастера и формы входа.
                    WebElement database = visible(driver, "select#dbType, select#databaseType, select[name=databaseType]"); // В TeamCity 2026.2.2 выбор БД имеет id dbType.
                    WebElement data = visible(driver, "#dataDir, input[name=dataDir]"); // Используем стандартный каталог данных из Docker-образа.
                    WebElement license = visible(driver, "#acceptLicenseAgreement"); // В TeamCity 2026.2.2 лицензию принимает кнопка, а checkbox относится к отправке статистики.
                    if (username != null && passwords.size() >= 2) { // Первый администратор создаётся только на соответствующей форме.
                        stage = "создание администратора"; username.clear(); username.sendKeys(InfraSupport.env("ADMIN_USERNAME", "")); // Логин берётся из окружения.
                        for (WebElement password : passwords) { password.clear(); password.sendKeys(InfraSupport.env("ADMIN_PASSWORD", "")); } // Пароль и подтверждение заполняются одинаково.
                        clickContinue(driver); // Сервер получает запрос создания администратора.
                    } else if (license != null) { // Этот этап может появиться до или после выбора БД.
                        stage = "принятие лицензионного соглашения"; WebElement statistics = visible(driver, "#licenseAgreementConsent"); if (statistics != null && statistics.isSelected()) { statistics.click(); } license.click(); // Принимаем лицензию без включения отправки статистики.
                    } else if (database != null) { // Выбираем только встроенную БД временного тестового стенда.
                        stage = "выбор встроенной базы данных"; Select select = new Select(database); // Внешний PostgreSQL для этой задачи не требуется.
                        WebElement internal = select.getOptions().stream().filter(option -> (option.getText() + " " + option.getAttribute("value")).toLowerCase(Locale.ROOT).matches(".*(hsql|internal).*")).findFirst().orElseThrow(() -> new InfraSupport.PermanentFailure("Не найдена встроенная БД TeamCity")); // Не выбираем случайную внешнюю БД.
                        select.selectByValue(internal.getAttribute("value")); clickContinue(driver); // Подтверждаем выбор встроенной БД.
                    } else if (data != null || (visible(driver, "#proceedButton") != null && driver.getTitle().contains("TeamCity First Start"))) { // DOM не содержит служебного комментария перед html, поэтому этап определяется по заголовку страницы.
                        stage = "подтверждение каталога данных"; clickContinue(driver); // Не подменяем серверный путь путём локальной машины.
                    } else if (username != null && passwords.size() == 1) { // Форма входа означает завершённую настройку.
                        var response = InfraSupport.request(base, "/app/rest/server", "GET", null, true); // Проверяем переданные учётные данные без изменения пароля.
                        if (response.statusCode() == 200) { return; } // Уже существующий администратор подходит для тестов.
                        throw new InfraSupport.PermanentFailure("TeamCity настроен, но административный API недоступен: HTTP " + response.statusCode()); // Не создаём второго администратора вместо исправления доступа.
                    } else { // Во время перезапуска мастера может быть только информационная страница.
                        var health = InfraSupport.request(base, "/healthCheck/ready", "GET", null, false); // Готовность подтверждается отдельным HTTP-запросом.
                        if (health.statusCode() == 200) { try { if (InfraSupport.request(base, "/app/rest/server", "GET", null, true).statusCode() == 200) { return; } } catch (InfraSupport.PermanentFailure ignored) { /* После БД форма первого администратора может появиться с задержкой. */ } } // Неверные данные готового сервера отдельно проверяются на форме входа.
                    } // Конец определения текущего этапа.
                    if (!stage.equals(lastStage)) { System.out.println("Bootstrap: " + stage); lastStage = stage; } // Понятный ход настройки без вывода секретов.
                } catch (InfraSupport.PermanentFailure failure) { throw failure; } catch (WebDriverException temporary) { /* Смена страницы после submit повторно проверяется до общего deadline. */ } catch (java.io.IOException temporary) { /* Перезапуск сервера после выбора БД временно закрывает HTTP. */ } // Постоянные ошибки доступа не скрываются.
                Thread.sleep(Math.min(2000, Math.max(1, deadline - System.currentTimeMillis()))); // Интервал совпадает с инфраструктурным polling.
            } // Конец ожидания всех этапов.
            throw new IllegalStateException("Первоначальная настройка TeamCity не завершилась; последний этап: " + lastStage); // Неизвестная страница приводит к ограниченному отказу.
        } catch (Exception failure) { originalFailure = failure; snapshot(driver, artifacts.resolve("bootstrap-failure.png")); throw failure; } // Снимок помогает понять несоответствие мастера версии.
        finally { try { driver.quit(); } catch (Exception close) { if (originalFailure != null) { originalFailure.addSuppressed(close); } else { throw close; } } } // Сессия закрывается, а исходная ошибка сохраняет приоритет.
    } // Конец первоначальной настройки.
    static void snapshot(RemoteWebDriver driver, Path file) { // Диагностическое изображение не должно показывать введённый пароль.
        try { ((JavascriptExecutor) driver).executeScript("document.querySelectorAll('input[type=password]').forEach(e => e.value = '')"); Files.createDirectories(file.getParent()); Files.write(file, driver.getScreenshotAs(OutputType.BYTES)); } catch (Exception ignored) { /* Недоступный браузер не должен скрыть исходную ошибку. */ } // Снимок является необязательной частью диагностики.
    } // Конец безопасного снимка экрана.
    interface Observer { void observe() throws Exception; } // Контроллер может измерить ресурсы до закрытия браузеров.
    static void checkBrowsers(String remote, int count, Path artifacts, long deadline) throws Exception { // Обычная readiness использует один браузер без отдельного измерения пика.
        checkBrowsers(remote, count, artifacts, deadline, () -> {}); // Публичная сигнатура readiness остаётся простой.
    } // Конец варианта без измерения ресурсов.
    static void checkBrowsers(String remote, int count, Path artifacts, long deadline, Observer observer) throws Exception { // Все созданные сессии удерживаются одновременно.
        List<RemoteWebDriver> drivers = new ArrayList<>(); // Реестр принадлежит только этой инфраструктурной проверке.
        Exception failure = null; // Ошибка очистки добавляется к исходной ошибке, а не заменяет её.
        try { // Частично созданный набор также будет закрыт.
            for (int index = 0; index < count; index++) { drivers.add(browser(remote, deadline)); } // К моменту проверки открыты все count браузеров.
            for (RemoteWebDriver driver : drivers) { driver.get("http://teamcity:8111/login.html"); if (visible(driver, "#username, #input_teamcityUsername, input[name=username]") == null) { throw new IllegalStateException("Chrome не открыл форму входа TeamCity: " + driver.getTitle()); } } // Проверяем доступность приложения из каждой сессии.
            for (RemoteWebDriver driver : drivers) { if (Boolean.TRUE.equals(driver.executeScript("return CSS.supports('anchor-name: --testops') && !CSS.supports('position-area: bottom')"))) { throw new IllegalStateException("Chrome имеет неполную CSS Anchor Positioning; выполните up для применения browser.Dockerfile перед UI-тестами"); } } // Неполная поддержка API выводит меню TeamCity за пределы окна, поэтому одна открытая страница ещё не доказывает совместимость.
            var status = InfraSupport.request(remote.replace("/wd/hub", ""), "/status", "GET", null, false); // Selenoid должен видеть одновременно открытые сессии.
            Object used = InfraSupport.object(status.body()).get("used"); // Число активных сессий берётся из фактической статистики.
            if (status.statusCode() != 200 || !(used instanceof Number number) || number.intValue() < count) { throw new IllegalStateException("Selenoid не подтвердил " + count + " одновременно открытых сессий"); } // Счётчик настроек сам по себе не доказывает параллельность.
            observer.observe(); // CPU и память измеряются до закрытия проверяемого набора.
            InfraSupport.writeJson(artifacts.resolve("browser-check.json"), Map.of("requested", count, "active", used, "status", "passed")); // Результат доступен для приёмки.
        } catch (Exception error) { failure = error; if (!drivers.isEmpty()) { snapshot(drivers.getFirst(), artifacts.resolve("browser-failure.png")); } } // Сохраняем исходную причину до очистки.
        finally { // Закрываются также браузеры, созданные до ошибки последней сессии.
            for (RemoteWebDriver driver : drivers) { try { driver.quit(); } catch (Exception closeError) { if (failure == null) { failure = closeError; } else { failure.addSuppressed(closeError); } } } // Ошибка одной сессии не мешает закрыть остальные.
        } // Конец гарантированного закрытия браузеров.
        if (failure != null) { throw failure; } // Не объявляем успешной проверку с неуспешной очисткой.
    } // Конец проверки реальных браузерных сессий.
} // Конец инфраструктурной браузерной программы.
