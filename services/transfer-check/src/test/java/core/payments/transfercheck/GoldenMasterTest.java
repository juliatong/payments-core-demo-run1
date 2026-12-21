package core.payments.transfercheck;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs every golden-master input in legacy/fixtures/input through the service and
 * compares the output, line by line, with what legacy TRFCHK recorded in
 * legacy/fixtures/expected. Writes target/parity-report.md for the pull request.
 */
class GoldenMasterTest {

    private static final Path FIXTURES = Path.of(System.getProperty("fixtures.dir", "../../legacy/fixtures"));
    private static final Path REPORT = Path.of(System.getProperty("report.dir", "target"), "parity-report.md");

    @TestFactory
    Stream<DynamicTest> everyFixtureMatchesLegacy() throws IOException {
        List<Path> inputs;
        try (var files = Files.list(FIXTURES.resolve("input"))) {
            inputs = files.filter(p -> p.toString().endsWith(".dat")).sorted().toList();
        }
        assertFalse(inputs.isEmpty(), "no golden-master inputs in " + FIXTURES.toAbsolutePath());

        var rows = new ArrayList<String>();
        var tests = new ArrayList<DynamicTest>();
        for (Path input : inputs) {
            String name = input.getFileName().toString().replaceFirst("\\.dat$", "");
            List<String> expected = Files.readAllLines(FIXTURES.resolve("expected").resolve(name + ".out"));
            List<String> actual = run(input);
            List<String> diffs = diff(expected, actual);
            rows.add("| `%s` | %d | %d | %d | %s |".formatted(
                    name, expected.size(), actual.size(), diffs.size(), diffs.isEmpty() ? "✅" : "❌"));
            for (String d : diffs.subList(0, Math.min(diffs.size(), 20))) {
                rows.add("|  |  |  |  | `" + d + "` |");
            }
            tests.add(DynamicTest.dynamicTest(name, () -> {
                assertEquals(expected.size(), actual.size(), "record count");
                assertTrue(diffs.isEmpty(), "differences:\n" + String.join("\n", diffs));
            }));
        }
        writeReport(rows);
        return tests.stream();
    }

    private static List<String> run(Path input) throws IOException {
        var check = new TransferCheck();
        var out = new ArrayList<String>();
        for (var req : Main.parseBody(Files.readString(input))) {
            out.add(check.check(req).format());
        }
        return out;
    }

    private static List<String> diff(List<String> expected, List<String> actual) {
        var diffs = new ArrayList<String>();
        for (int i = 0; i < Math.max(expected.size(), actual.size()); i++) {
            String e = i < expected.size() ? expected.get(i) : "<missing>";
            String a = i < actual.size() ? actual.get(i) : "<missing>";
            if (!e.equals(a)) {
                diffs.add("line %d: legacy `%s` service `%s`".formatted(i + 1, e, a));
            }
        }
        return diffs;
    }

    private static void writeReport(List<String> rows) throws IOException {
        var lines = new ArrayList<String>();
        lines.add("### Golden master: transfer-check service vs legacy TRFCHK");
        lines.add("");
        lines.add("| Fixture | Legacy records | Service records | Differences | Match |");
        lines.add("|---|---|---|---|---|");
        lines.addAll(rows);
        Files.createDirectories(REPORT.getParent());
        Files.write(REPORT, lines);
    }
}
