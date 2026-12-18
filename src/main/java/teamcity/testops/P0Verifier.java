package teamcity.testops;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

public final class P0Verifier {
    private static final String BASE_PACKAGE = "teamcity.";
    private static final List<String> STAGES = List.of("api", "ui");

    private static final String REGISTRY_DELIMITER = ";";
    private static final List<String> REGISTRY_COLUMNS = List.of("stage", "caseId", "className", "displayName");
    private static final String HEADER = String.join(REGISTRY_DELIMITER, REGISTRY_COLUMNS);

    private static final String SUREFIRE_REPORTS_DIRECTORY = "surefire-reports";
    private static final String REPORT_PREFIX = "TEST-";
    private static final String REPORT_EXTENSION = ".xml";

    private static final String RESULT_PASS = "PASS";
    private static final String RESULT_FAIL = "FAIL";
    private static final int EXPECTED_ARGUMENT_COUNT = 3;
    private static final int EXIT_SUCCESS = 0;
    private static final int EXIT_FAILURE = 1;
    private static final int EXIT_INVALID_ARGUMENTS = 2;

    private P0Verifier() {
    }

    private record Key(String stage, String className, String displayName) {
    }

    private record Required(String caseId, Key key) {
    }

    private record Reported(Key key, Status status) {
    }

    private enum Status {
        PASSED, FAILED, ERROR, SKIPPED, MISSING, DUPLICATE
    }

    private record Result(Required required, Status status) {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != EXPECTED_ARGUMENT_COUNT) {
            System.err.println("Usage: P0Verifier <registry> <testops-directory> <summary.json>");
            System.exit(EXIT_INVALID_ARGUMENTS);
        }
        String registry = args[0];
        String testOpsDirectory = args[1];
        Path output = Path.of(args[2]);
        Files.deleteIfExists(output);
        List<String> problems = new ArrayList<>();
        List<Required> required = List.of();
        try {
            required = readRegistry(Path.of(registry));
        } catch (IOException | IllegalArgumentException e) {
            problems.add("Invalid P0 registry: " + e.getMessage());
        }

        Map<Key, List<Status>> actual = new HashMap<>();
        for (String stage : STAGES) {
            Path directory = Path.of(testOpsDirectory, stage, SUREFIRE_REPORTS_DIRECTORY);
            readReports(directory, stage, actual, problems);
        }

        List<Result> results = new ArrayList<>();
        for (Required item : required) {
            List<Status> found = actual.getOrDefault(item.key(), List.of());
            Status status;
            if (found.isEmpty()) {
                status = Status.MISSING;
            } else if (found.size() != 1) {
                status = Status.DUPLICATE;
            } else {
                status = found.getFirst();
            }
            results.add(new Result(item, status));
            if (status != Status.PASSED) {
                System.out.printf("%s | %s | %s%n", status, item.caseId(), item.key().displayName());
            }
        }
        long passed = results.stream().filter(r -> r.status() == Status.PASSED).count();
        boolean success = !required.isEmpty() && passed == required.size() && problems.isEmpty();
        String verdict = success ? RESULT_PASS : RESULT_FAIL;
        writeSummary(output, results, problems, verdict);
        System.out.printf("P0: %s (%d/%d passed)%n", verdict, passed, required.size());
        problems.forEach(System.err::println);
        System.exit(success ? EXIT_SUCCESS : EXIT_FAILURE);
    }

    private static String stagePackagePrefix(String stage) {
        return BASE_PACKAGE + stage + ".";
    }

    private static List<Required> readRegistry(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !HEADER.equals(lines.getFirst().replaceFirst("^\uFEFF", ""))) {
            throw new IllegalArgumentException("Expected header: " + HEADER);
        }
        List<Required> required = new ArrayList<>();
        Set<Key> keys = new HashSet<>();
        Set<String> stages = new HashSet<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            // Keep trailing empty fields. Quotation marks are literal, not CSV escaping.
            String[] fields = line.split(REGISTRY_DELIMITER, -1);
            if (fields.length != REGISTRY_COLUMNS.size()) {
                throw new IllegalArgumentException("Invalid registry row " + (i + 1));
            }

            String stage = fields[0];
            String caseId = fields[1];
            String className = fields[2];
            String displayName = fields[3];
            if (!STAGES.contains(stage) || caseId.isBlank()
                    || !className.startsWith(stagePackagePrefix(stage))
                    || !displayName.startsWith(caseId + " ")) {
                throw new IllegalArgumentException("Invalid registry row " + (i + 1));
            }

            Key key = new Key(stage, className, displayName);
            if (!keys.add(key)) {
                throw new IllegalArgumentException("Duplicate registry row " + (i + 1));
            }
            required.add(new Required(caseId, key));
            stages.add(stage);
        }
        if (!stages.containsAll(STAGES)) {
            throw new IllegalArgumentException("Registry must contain both API and UI cases");
        }
        return required;
    }

    private static void readReports(Path directory, String stage, Map<Key, List<Status>> actual,
            List<String> problems) {
        List<Path> reports;
        try (var files = Files.list(directory)) {
            reports = files.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().startsWith(REPORT_PREFIX))
                    .filter(p -> p.getFileName().toString().endsWith(REPORT_EXTENSION))
                    .sorted().toList();
        } catch (IOException e) {
            problems.add(stage + ": cannot read Surefire directory");
            return;
        }
        if (reports.isEmpty()) {
            problems.add(stage + ": no Surefire XML reports");
        }
        for (Path report : reports) {
            try {
                readReport(report, stage, actual);
            } catch (IllegalArgumentException e) {
                problems.add(stage + ": invalid report " + report.getFileName() + ": " + e.getMessage());
            } catch (IOException | SAXException | ParserConfigurationException e) {
                problems.add(stage + ": invalid report " + report.getFileName());
            }
        }
    }

    private static void readReport(Path report, String stage, Map<Key, List<Status>> actual)
            throws IOException, SAXException, ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        Element suite = factory.newDocumentBuilder().parse(report.toFile()).getDocumentElement();
        if (!"testsuite".equals(suite.getTagName())) {
            throw new IllegalArgumentException("Expected testsuite root");
        }
        var cases = suite.getElementsByTagName("testcase");
        List<Reported> reported = new ArrayList<>();
        int failures = 0;
        int errors = 0;
        int skipped = 0;
        for (int i = 0; i < cases.getLength(); i++) {
            Element test = (Element) cases.item(i);
            String className = test.getAttribute("classname");
            String displayName = test.getAttribute("name");
            if (test.getParentNode() != suite || !className.startsWith(stagePackagePrefix(stage))
                    || displayName.isBlank()) {
                throw new IllegalArgumentException("Unexpected testcase identity or location");
            }
            switch (readTerminalStatus(test)) {
                case FAILED -> failures++;
                case ERROR -> errors++;
                case SKIPPED -> skipped++;
                default -> {
                }
            }
            Key key = new Key(stage, className, displayName);
            reported.add(new Reported(key, readStatus(test)));
        }
        requireCount(suite, "tests", cases.getLength());
        requireCount(suite, "failures", failures);
        requireCount(suite, "errors", errors);
        requireCount(suite, "skipped", skipped);

        // Do not import any testcase from a report with inconsistent counters.
        for (Reported item : reported) {
            actual.computeIfAbsent(item.key(), ignored -> new ArrayList<>()).add(item.status());
        }
    }

    private static void requireCount(Element suite, String attribute, int actual) {
        int declared;
        try {
            declared = Integer.parseInt(suite.getAttribute(attribute));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Missing or invalid counter: " + attribute);
        }
        if (declared < 0 || declared != actual) {
            throw new IllegalArgumentException("Counter " + attribute + ": declared=" + declared
                    + ", actual=" + actual);
        }
    }

    // Surefire counts terminal outcomes, not flaky or rerun diagnostic elements.
    private static Status readTerminalStatus(Element test) {
        Status status = Status.PASSED;
        for (Node node = test.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) {
                Status outcome = switch (element.getTagName()) {
                    case "failure" -> Status.FAILED;
                    case "error" -> Status.ERROR;
                    case "skipped" -> Status.SKIPPED;
                    default -> Status.PASSED;
                };
                if (outcome != Status.PASSED) {
                    if (status != Status.PASSED) {
                        throw new IllegalArgumentException("Multiple terminal outcomes in testcase");
                    }
                    status = outcome;
                }
            }
        }
        return status;
    }

    private static Status readStatus(Element test) {
        Status status = Status.PASSED;
        for (Node node = test.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) {
                switch (element.getTagName()) {
                    case "error", "rerunError", "flakyError" -> {
                        return Status.ERROR;
                    }
                    case "failure", "rerunFailure", "flakyFailure" -> status = Status.FAILED;
                    case "skipped" -> {
                        if (status == Status.PASSED) {
                            status = Status.SKIPPED;
                        }
                    }
                    default -> {
                    }
                }
            }
        }
        return status;
    }

    private static void writeSummary(Path output, List<Result> results, List<String> problems,
            String verdict) throws IOException {
        StringBuilder json = new StringBuilder();
        json.append("{\n  \"status\": ").append(quote(verdict));
        json.append(",\n  \"expected\": ").append(results.size());
        for (Status status : Status.values()) {
            long count = results.stream().filter(r -> r.status() == status).count();
            json.append(",\n  ").append(quote(status.name().toLowerCase(java.util.Locale.ROOT)))
                    .append(": ").append(count);
        }
        json.append(",\n  \"problems\": [");
        for (int i = 0; i < problems.size(); i++) {
            if (i > 0) {
                json.append(", ");
            }
            json.append(quote(problems.get(i)));
        }
        json.append("],\n  \"results\": [");
        for (int i = 0; i < results.size(); i++) {
            Result result = results.get(i);
            Required item = result.required();
            Key key = item.key();
            if (i > 0) {
                json.append(',');
            }
            json.append("\n    {\"stage\": ").append(quote(key.stage()))
                    .append(", \"caseId\": ").append(quote(item.caseId()))
                    .append(", \"className\": ").append(quote(key.className()))
                    .append(", \"displayName\": ").append(quote(key.displayName()))
                    .append(", \"status\": ").append(quote(result.status().name())).append('}');
        }
        json.append("\n  ]\n}\n");
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, json.toString(), StandardCharsets.UTF_8);
    }

    private static String quote(String value) {
        StringBuilder escaped = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (ch < 32) {
                        escaped.append(String.format("\\u%04x", (int) ch));
                    } else {
                        escaped.append(ch);
                    }
                }
            }
        }
        return escaped.append('"').toString();
    }
}
