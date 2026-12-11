package common.storage;

import io.qameta.allure.Allure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.requesters.CrudRequester;
import teamcity.api.specs.RequestSpecs;
import teamcity.api.specs.ResponseSpecs;

import java.util.*;

/**
 * ЕДИНЫЙ реестр всего, что тест создал или изменил на сервере, и его очистка.
 * <p>
 * Как пользоваться:
 * - steps-класс создал сущность  -> TestDataStorage.registerDeletion(...)
 * - steps-класс что-то изменил   -> TestDataStorage.register("описание", () -> откат)
 * - тест закончился              -> TestDataCleanupExtension вызывает TestDataStorage.clean()
 * <p>
 * Правила очистки:
 * 1. LIFO — откатываем в обратном порядке (билд конфигурация -> проект -> пользователь),
 * поэтому зависимые сущности удаляются раньше тех, от которых они зависят.
 * 2. Удаляет ВСЕГДА системный админ — кто бы ни создавал (у пользователя может не быть прав,
 * а сам пользователь к этому моменту может быть уже удалён).
 * 3. Идемпотентность — 404 тоже успех: тест мог удалить сущность сам,
 * а удаление проекта каскадно удаляет его билд конфигурации.
 * 4. Пытаемся выполнить ВСЁ, даже если что-то упало; ошибки собираем и в конце
 * сообщаем одним исключением — утечка данных не должна проходить незаметно.
 * <p>
 * ThreadLocal — у каждого потока своё хранилище, параллельные тесты не мешают друг другу
 * (JUnit выполняет тест, его @BeforeEach и @AfterEach в одном потоке).
 * Поэтому данные создаём в @BeforeEach или в самом тесте, но НЕ в @BeforeAll.
 */
public final class TestDataStorage {
    private static final Logger LOGGER = LoggerFactory.getLogger(TestDataStorage.class);

    private static final ThreadLocal<Deque<CleanupAction>> ACTIONS = ThreadLocal.withInitial(ArrayDeque::new);

    private TestDataStorage() {
    }

    /**
     * Запомнить сущность для удаления после теста.
     * DELETE отправит системный админ; 200/204 — удалено, 404 — уже удалено раньше.
     *
     * @param description    для лога, например "project QA1Project_ABCD"
     * @param endpoint       куда отправить DELETE, например Endpoint.PROJECT
     * @param pathParameters параметры пути, например Map.of("projectLocator", "id:QA1Project_ABCD")
     */
    public static void registerDeletion(String description, Endpoint endpoint, Map<String, ?> pathParameters) {
        register(
                description,
                () -> Allure.step("Удалить тестовые данные: " + description, () -> {
                    new CrudRequester(RequestSpecs.systemAdminSpec(), endpoint, ResponseSpecs.deletedOrNotFound())
                            .delete(pathParameters);
                })
        );
    }

    /**
     * Запомнить произвольное действие отката (паттерн Command), если это не просто DELETE.
     * Например: вернуть агента в пул по умолчанию.
     */
    public static void register(String description, Runnable cleanup) {
        ACTIONS.get().push(new CleanupAction(description, cleanup));
    }

    /**
     * Выполнить все действия отката текущего теста в обратном порядке.
     */
    public static void clean() {
        Deque<CleanupAction> actions = ACTIONS.get();
        List<Throwable> failures = new ArrayList<>();

        try {
            while (!actions.isEmpty()) {
                CleanupAction action = actions.pop();
                try {
                    action.cleanup().run();
                    LOGGER.info("[CLEANUP] Done: {}", action.description());
                } catch (AssertionError | RuntimeException e) {
                    LOGGER.error("[CLEANUP] Failed: {} — {}", action.description(), e.getMessage());
                    failures.add(e);
                }
            }
        } finally {
            ACTIONS.remove();
        }

        if (!failures.isEmpty()) {
            IllegalStateException leak = new IllegalStateException(
                    "Не удалось очистить тестовые данные: " + failures.size()
                            + " шт. (подробности в suppressed и в логе)");
            failures.forEach(leak::addSuppressed);
            throw leak;
        }
    }

    /**
     * Одна «записка»: что откатываем (для лога) и как откатить.
     */
    private record CleanupAction(String description, Runnable cleanup) {
    }
}
