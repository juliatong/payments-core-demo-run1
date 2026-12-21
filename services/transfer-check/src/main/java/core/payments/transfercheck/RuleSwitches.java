package core.payments.transfercheck;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Rules that can be switched on or off per cell without a deployment.
 * The file (deploy/transfer-check-rules.properties) is read on every request.
 * Lines are {@code <cell>.<rule>=on|off}. A missing file, cell or rule, or any
 * value other than {@code on}, means off, which is how TRFCHK behaves.
 */
public final class RuleSwitches {

    public static final String NEW_PAYEE_COOLING = "new-payee-cooling";

    private final Path file;

    public RuleSwitches(Path file) {
        this.file = file;
    }

    /** All rules off, whatever the file says. */
    public static RuleSwitches allOff() {
        return new RuleSwitches(null);
    }

    public boolean isOn(String rule, String cell) {
        if (file == null || cell == null) {
            return false;
        }
        var props = new Properties();
        try (Reader in = Files.newBufferedReader(file)) {
            props.load(in);
        } catch (NoSuchFileException e) {
            return false;
        } catch (IOException | IllegalArgumentException e) {
            System.out.printf("transfer-check: cannot read %s (%s), %s off%n", file, e, rule);
            return false;
        }
        return "on".equals(props.getProperty(cell + "." + rule, "off").trim());
    }
}
