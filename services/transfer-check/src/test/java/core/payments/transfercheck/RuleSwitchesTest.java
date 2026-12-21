package core.payments.transfercheck;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleSwitchesTest {

    private static final String RULE = RuleSwitches.NEW_PAYEE_COOLING;

    @TempDir
    Path dir;

    @Test
    void onlyAnExplicitOnForTheCellSwitchesTheRuleOn() throws IOException {
        Path file = dir.resolve("rules.properties");
        Files.writeString(file, """
                # comment
                cell-1.new-payee-cooling=on
                cell-2.new-payee-cooling=off
                cell-3.new-payee-cooling=yes
                """);
        var rules = new RuleSwitches(file);
        assertTrue(rules.isOn(RULE, "cell-1"));
        assertFalse(rules.isOn(RULE, "cell-2"));
        assertFalse(rules.isOn(RULE, "cell-3"));
        assertFalse(rules.isOn(RULE, "cell-9"));
        assertFalse(rules.isOn(RULE, null));
        assertFalse(rules.isOn("other-rule", "cell-1"));
    }

    @Test
    void missingFileMeansOff() {
        assertFalse(new RuleSwitches(dir.resolve("absent.properties")).isOn(RULE, "cell-1"));
        assertFalse(RuleSwitches.allOff().isOn(RULE, "cell-1"));
    }

    @Test
    void readsTheFileOnEveryCall() throws IOException {
        Path file = dir.resolve("rules.properties");
        var rules = new RuleSwitches(file);
        Files.writeString(file, "cell-1.new-payee-cooling=on\n");
        assertTrue(rules.isOn(RULE, "cell-1"));
        Files.writeString(file, "cell-1.new-payee-cooling=off\n");
        assertFalse(rules.isOn(RULE, "cell-1"));
    }
}
