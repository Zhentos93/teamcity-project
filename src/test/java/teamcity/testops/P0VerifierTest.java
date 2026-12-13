package teamcity.testops;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class P0VerifierTest {
    private static final String API_CLASS = "teamcity.api.ExampleApiTest";
    private static final String UI_CLASS = "teamcity.ui.ExampleUiTest";
    private static final String FIRST = "USR-14 Неверный пароль \"пустой\"";
    private static final String SECOND = "USR-14 Неверный пароль \"с пробелом\"";
    private static final String UI = "UI-USR-01 Вход";
    private static final String HEADER = "stage;caseId;className;displayName\n";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TempDir
    Path temp;

    private Path registry;
    private Path reports;
    private Path summary;

    @BeforeEach
    void prepare() throws Exception {
        registry = temp.resolve("required-p0.csv");
        reports = temp.resolve("testops");
        summary = reports.resolve("p0-summary.json");
        Files.writeString(registry, HEADER
                + "api;USR-14;" + API_CLASS + ";" + FIRST + "\n"
                + "api;USR-14;" + API_CLASS + ";" + SECOND + "\n"
                + "ui;UI-USR-01;" + UI_CLASS + ";" + UI + "\n", StandardCharsets.UTF_8);
        writeReport("api", 2, 0, 0, 0, testCase(API_CLASS, FIRST, "") + testCase(API_CLASS, SECOND, ""));
        writeReport("ui", 1, 0, 0, 0, testCase(UI_CLASS, UI, ""));
    }

    @Test
    void acceptsCompleteSuccessfulRun() throws Exception {
        JsonNode result = verify(0);
        assertEquals("PASS", result.get("status").asString(""));
        assertEquals(3, result.get("expected").asInt());
        assertEquals(3, result.get("passed").asInt());
        assertEquals(0, result.get("problems").size());
        assertEquals(FIRST, result.get("results").get(0).get("displayName").asString(""));
    }

    @Test
    void rejectsMissingParameterizedVariantEvenWhenCountMatches() throws Exception {
        writeReport("api", 2, 0, 0, 0, testCase(API_CLASS, FIRST, "")
                + testCase(API_CLASS, "USR-14 Другой вариант", ""));
        JsonNode result = verifyFailure();
        assertEquals(1, result.get("missing").asInt());
        assertEquals(2, result.get("passed").asInt());
    }

    @Test
    void rejectsDuplicateVariant() throws Exception {
        writeReport("api", 2, 0, 0, 0, testCase(API_CLASS, FIRST, "") + testCase(API_CLASS, FIRST, ""));
        JsonNode result = verifyFailure();
        assertEquals(1, result.get("duplicate").asInt());
        assertEquals(1, result.get("missing").asInt());
    }

    @Test
    void rejectsSkippedTest() throws Exception {
        writeReport("ui", 1, 0, 0, 1, testCase(UI_CLASS, UI, "<skipped/>"));
        assertEquals(1, verifyFailure().get("skipped").asInt());
    }

    @Test
    void rejectsAssertionFailure() throws Exception {
        writeReport("ui", 1, 1, 0, 0, testCase(UI_CLASS, UI, "<failure/>"));
        assertEquals(1, verifyFailure().get("failed").asInt());
    }

    @Test
    void rejectsTestError() throws Exception {
        writeReport("ui", 1, 0, 1, 0, testCase(UI_CLASS, UI, "<error/>"));
        assertEquals(1, verifyFailure().get("error").asInt());
    }

    @Test
    void rejectsMissingReport() throws Exception {
        Files.delete(reportPath("ui"));
        JsonNode result = verifyFailure();
        assertEquals(1, result.get("missing").asInt());
        assertTrue(result.get("problems").size() > 0);
    }

    @Test
    void rejectsMalformedXml() throws Exception {
        Files.writeString(reportPath("ui"), "<testsuite>", StandardCharsets.UTF_8);
        JsonNode result = verifyFailure();
        assertTrue(result.get("problems").size() > 0);
    }

    @Test
    void rejectsInvalidRegistry() throws Exception {
        Files.writeString(registry, HEADER, StandardCharsets.UTF_8);
        JsonNode result = verifyFailure();
        assertTrue(result.get("problems").size() > 0);
    }

    @Test
    void rejectsDuplicateRegistryRow() throws Exception {
        Files.writeString(registry, Files.readString(registry)
                + "api;USR-14;" + API_CLASS + ";" + FIRST + "\n", StandardCharsets.UTF_8);
        assertTrue(verifyFailure().get("problems").size() > 0);
    }

    @Test
    void rejectsFlakyTest() throws Exception {
        writeReport("ui", 1, 0, 0, 0, testCase(UI_CLASS, UI, "<flakyFailure/>"));
        assertEquals(1, verifyFailure().get("failed").asInt());
    }

    @Test
    void rejectsIncorrectTestCount() throws Exception {
        writeReport("ui", 2, 0, 0, 0, testCase(UI_CLASS, UI, ""));
        assertInvalidReport("Counter tests");
    }

    @Test
    void rejectsIncorrectErrorCount() throws Exception {
        writeReport("ui", 1, 0, 1, 0, testCase(UI_CLASS, UI, ""));
        assertInvalidReport("Counter errors");
    }

    @Test
    void rejectsIncorrectFailureCount() throws Exception {
        writeReport("ui", 1, 0, 0, 0, testCase(UI_CLASS, UI, "<failure/>"));
        assertInvalidReport("Counter failures");
    }

    @Test
    void rejectsIncorrectSkippedCount() throws Exception {
        writeReport("ui", 1, 0, 0, 1, testCase(UI_CLASS, UI, ""));
        assertInvalidReport("Counter skipped");
    }

    @Test
    void rejectsMissingCounter() throws Exception {
        Files.writeString(reportPath("ui"), "<testsuite tests=\"1\" failures=\"0\" errors=\"0\">"
                + testCase(UI_CLASS, UI, "") + "</testsuite>", StandardCharsets.UTF_8);
        assertInvalidReport("Missing or invalid counter: skipped");
    }

    @Test
    void rejectsNonNumericCounter() throws Exception {
        Files.writeString(reportPath("ui"),
                "<testsuite tests=\"invalid\" failures=\"0\" errors=\"0\" skipped=\"0\">"
                        + testCase(UI_CLASS, UI, "") + "</testsuite>", StandardCharsets.UTF_8);
        assertInvalidReport("Missing or invalid counter: tests");
    }

    @Test
    void rejectsNegativeCounter() throws Exception {
        writeReport("ui", 1, 0, -1, 0, testCase(UI_CLASS, UI, ""));
        assertInvalidReport("Counter errors");
    }

    @Test
    void rejectsConflictingTerminalOutcomes() throws Exception {
        writeReport("ui", 1, 1, 1, 0, testCase(UI_CLASS, UI, "<failure/><error/>"));
        assertInvalidReport("Multiple terminal outcomes");
    }

    private void assertInvalidReport(String message) throws Exception {
        JsonNode result = verifyFailure();
        assertEquals(2, result.get("passed").asInt());
        assertEquals(1, result.get("missing").asInt());
        assertEquals(1, result.get("problems").size());
        assertTrue(result.get("problems").get(0).asString("").contains(message));
    }

    private JsonNode verifyFailure() throws Exception {
        JsonNode result = verify(1);
        assertEquals("FAIL", result.get("status").asString(""));
        return result;
    }

    private JsonNode verify(int expectedExit) throws Exception {
        Path bin = Path.of(System.getProperty("java.home"), "bin");
        Path java = Files.exists(bin.resolve("java.exe")) ? bin.resolve("java.exe") : bin.resolve("java");
        Path classes = Path.of(P0Verifier.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path log = temp.resolve("verifier.log");
        Process process = new ProcessBuilder(java.toString(), "-cp", classes.toString(),
                P0Verifier.class.getName(), registry.toString(), reports.toString(), summary.toString())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "P0Verifier timed out");
            assertEquals(expectedExit, process.exitValue(), new String(Files.readAllBytes(log), StandardCharsets.UTF_8));
            assertTrue(Files.isRegularFile(summary), "Summary must exist");
            return MAPPER.readTree(summary.toFile());
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    private Path reportPath(String stage) {
        return reports.resolve(stage).resolve("surefire-reports").resolve("TEST-example.xml");
    }

    private void writeReport(String stage, int tests, int failures, int errors, int skipped, String cases)
            throws Exception {
        Path report = reportPath(stage);
        Files.createDirectories(report.getParent());
        String xml = "<testsuite tests=\"%d\" failures=\"%d\" errors=\"%d\" skipped=\"%d\">%s</testsuite>"
                .formatted(tests, failures, errors, skipped, cases);
        Files.writeString(report, xml, StandardCharsets.UTF_8);
    }

    private static String testCase(String className, String name, String content) {
        return "<testcase classname=\"" + className + "\" name=\""
                + name.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")
                + "\">" + content + "</testcase>";
    }
}
