package teamcity.coverage;

import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import org.junit.platform.engine.support.descriptor.MethodSource;

public class ApiCoverageListener implements TestExecutionListener {
    private static final String API_PACKAGE = "teamcity.api.";
    private static final Path OUTPUT = Path.of("swagger-coverage-output");

    private final AtomicBoolean apiTestsRan = new AtomicBoolean(false);

    @Override
    public void testPlanExecutionStarted(TestPlan testPlan) {
        boolean hasApiTests = testPlan.getRoots().stream()
                .flatMap(root -> testPlan.getDescendants(root).stream())
                .anyMatch(ApiCoverageListener::isApiTest);
        if (hasApiTests) {
            cleanOutput();
        }
    }

    @Override
    public void executionFinished(TestIdentifier test, TestExecutionResult result) {
        if (isApiTest(test)) {
            apiTestsRan.set(true);
        }
    }

    @Override
    public void testPlanExecutionFinished(TestPlan testPlan) {
        if (!apiTestsRan.get()) {
            return;
        }
        try {
            System.out.println("API coverage report: " + ApiCoverageReport.generate().toUri());
        } catch (IOException e) {
            System.err.println("API coverage report не создан: " + e.getMessage());
        }
    }

    private static boolean isApiTest(TestIdentifier test) {
        return test.getSource()
                .filter(MethodSource.class::isInstance)
                .map(source -> ((MethodSource) source).getClassName())
                .filter(className -> className.startsWith(API_PACKAGE))
                .isPresent();
    }

    private static void cleanOutput() {
        if (!Files.isDirectory(OUTPUT)) {
            return;
        }
        try (Stream<Path> files = Files.list(OUTPUT)) {
            files.forEach(file -> file.toFile().delete());
        } catch (IOException e) {
            System.err.println("Не удалось очистить " + OUTPUT + ": " + e.getMessage());
        }
    }
}
