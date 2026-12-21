package core.payments.transfercheck;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** PAY-4: hold large first-time transfers to newly added payees. */
class NewPayeeCoolingTest {

    private static final Path FIXTURES = Path.of(System.getProperty("fixtures.dir", "../../legacy/fixtures"));

    private final TransferCheck check = new TransferCheck();

    static String record(String channel, int ageHours, int payeeTxns, String ccy, long amountCents, long fxMicros,
                         long balanceCents, long usedCents, long limitCents) {
        return "%-12sC000000001%-3sP000000001%05d%05d%s%011d%09d%013d%013d%013d".formatted(
                "N1", channel, ageHours, payeeTxns, ccy, amountCents, fxMicros, balanceCents, usedCents, limitCents);
    }

    private String decision(String record, boolean on) {
        return check.check(TransferRequest.parse(record), on).format().substring(13, 42).trim().replaceAll(" +", " ");
    }

    private static final long PLENTY = 99_999_999_99L;

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            // case,                                   channel, age, txns, ccy, amount (cents), fx (micros), expected
            "held: first transfer to new payee,        MOB,  0, 0, SGD, 600000,  1000000, HELD NEW_PAYEE_COOLING",
            "held on internet banking,                 IBK,  5, 0, SGD, 600000,  1000000, HELD NEW_PAYEE_COOLING",
            "held on wallet,                           WAL,  5, 0, SGD, 600000,  1000000, HELD NEW_PAYEE_COOLING",
            "SGD 2000.00 exactly is not held,          MOB,  0, 0, SGD, 200000,  1000000, APPROVED OK",
            "SGD 2000.01 is held,                      MOB,  0, 0, SGD, 200001,  1000000, HELD NEW_PAYEE_COOLING",
            "payee 23 hours old is held,               MOB, 23, 0, SGD, 600000,  1000000, HELD NEW_PAYEE_COOLING",
            "payee 24 hours old is not held,           MOB, 24, 0, SGD, 600000,  1000000, APPROVED OK",
            "second transfer to the payee is not held, MOB,  0, 1, SGD, 600000,  1000000, APPROVED OK",
            // USD 1,500.00 at 1.340000 = SGD 2,010.00 (fee 1% not counted)
            "foreign amount converted to SGD: held,    MOB,  0, 0, USD, 150000,  1340000, HELD NEW_PAYEE_COOLING",
            // USD 1,492.53 at 1.340000 = SGD 1,999.99; the 1% fee takes the debit over 2,000 but is not counted
            "fee is not counted towards the 2000,      MOB,  0, 0, USD, 149253,  1340000, APPROVED OK",
            // JPY 229,000 at 0.008734 = SGD 2,000.08
            "JPY converted to SGD: held,               WAL,  0, 0, JPY, 22900000, 8734,   HELD NEW_PAYEE_COOLING",
    })
    void appliesTheRuleWhenSwitchedOn(String name, String channel, int age, int txns, String ccy,
                                      long amount, long fx, String expected) {
        assertEquals(expected, decision(record(channel, age, txns, ccy, amount, fx, PLENTY, 0, PLENTY), true));
    }

    @Test
    void switchedOffEveryMatchingTransferIsApprovedAsToday() {
        assertEquals("APPROVED OK", decision(record("MOB", 0, 0, "SGD", 600000, 1000000, PLENTY, 0, PLENTY), false));
    }

    @Test
    void declinesStayDeclined() {
        assertEquals("DECLINED INSUFFICIENT_FUNDS",
                decision(record("MOB", 0, 0, "SGD", 600000, 1000000, 100, 0, PLENTY), true));
        assertEquals("DECLINED DAILY_LIMIT",
                decision(record("MOB", 0, 0, "SGD", 600000, 1000000, PLENTY, 0, 100), true));
        assertEquals("DECLINED INVALID_CHANNEL",
                decision(record("ATM", 0, 0, "SGD", 600000, 1000000, PLENTY, 0, PLENTY), true));
    }

    @Test
    void heldTransfersKeepTheirFeeAndTotalDebit() {
        String held = check.check(TransferRequest.parse(
                record("WAL", 0, 0, "EUR", 200000, 1437873, PLENTY, 0, PLENTY)), true).format();
        // EUR 2,000.00 at 1.437873 = SGD 2,875.74; wallet fee 1.5% = 43.13
        assertEquals("N1           HELD     NEW_PAYEE_COOLING    0000043.13 00000002918.87", held);
    }

    /**
     * Golden-master input with the rule on. The expected file is the legacy output with
     * every APPROVED record that meets the rule changed to HELD NEW_PAYEE_COOLING; nothing
     * else may change.
     */
    @Test
    void goldenMasterWithTheRuleOn() throws IOException {
        Path input = FIXTURES.resolve("input/sample-2026-11.dat");
        List<String> expected = Files.readAllLines(Path.of("src/test/resources/new-payee-cooling/sample-2026-11.out"));
        List<String> legacy = Files.readAllLines(FIXTURES.resolve("expected/sample-2026-11.out"));
        var actual = new ArrayList<String>();
        for (var req : Main.parseBody(Files.readString(input))) {
            actual.add(check.check(req, true).format());
        }
        assertEquals(expected, actual);

        long held = actual.stream().filter(l -> l.contains(" HELD ")).count();
        long changed = 0;
        for (int i = 0; i < legacy.size(); i++) {
            if (!legacy.get(i).equals(actual.get(i))) {
                changed++;
                assertEquals(legacy.get(i).replace("APPROVED OK                  ", "HELD     NEW_PAYEE_COOLING   "),
                        actual.get(i), "only APPROVED -> HELD may change");
            }
        }
        assertEquals(10, held);
        assertEquals(held, changed);
    }
}
