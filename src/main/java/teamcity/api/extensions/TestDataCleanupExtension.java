package teamcity.api.extensions;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import teamcity.api.storage.TestDataStorage;

/**
 * JUnit-расширение: после КАЖДОГО теста чистит TestDataStorage.
 * <p>
 * Срабатывает, даже если тест упал, и ПОСЛЕ всех @AfterEach-методов теста
 * (например, после восстановления состояния агента в AgentAndServerTest).
 * <p>
 * Подключается одной аннотацией: @ExtendWith(TestDataCleanupExtension.class)
 */
public class TestDataCleanupExtension implements AfterEachCallback {

    @Override
    public void afterEach(ExtensionContext context) {
        TestDataStorage.clean();
    }
}