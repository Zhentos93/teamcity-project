package teamcity.api.storage;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * JUnit-расширение: после КАЖДОГО теста чистит TestDataStorage.
 *
 * Срабатывает, даже если тест упал, и ПОСЛЕ всех @AfterEach-методов теста
 * (например, после восстановления состояния агента в AgentAndServerTest).
 *
 * Подключается одной аннотацией: @ExtendWith(TestDataCleanupExtension.class)
 */
public class TestDataCleanupExtension implements AfterEachCallback {

    @Override
    public void afterEach(ExtensionContext context) {
        TestDataStorage.clean();
    }
}