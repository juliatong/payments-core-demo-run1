package core.payments.transfercheck;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferCheckTest {

    private final TransferCheck check = new TransferCheck();

    static String record(String txn, String channel, String ccy, long amountCents, long fxMicros,
                         long balanceCents, long usedCents, long limitCents) {
        return "%-12sC000000001%-3sP000000001%05d%05d%s%011d%09d%013d%013d%013d".formatted(
                txn, channel, 0, 0, ccy, amountCents, fxMicros, balanceCents, usedCents, limitCents);
    }

    private String run(String record) {
        return check.check(TransferRequest.parse(record)).format();
    }

    @Test
    void approvesAnSgdTransferWithNoFee() {
        assertEquals("T1           APPROVED OK                   0000000.00 00000000100.00",
                run(record("T1", "MOB", "SGD", 10000, 1_000000, 100000, 0, 100000)));
    }

    @Test
    void chargesTheWalletFxFeeAndTruncatesIt() {
        // 123.45 EUR at 1.437873 = 177.505424 -> 177.50; fee 1.5% = 2.6625 -> 2.66
        assertEquals("T2           APPROVED OK                   0000002.66 00000000180.16",
                run(record("T2", "WAL", "EUR", 12345, 1_437873, 1_000_000, 0, 1_000_000)));
    }

    @Test
    void fundsAreCheckedBeforeTheDailyLimit() {
        assertEquals("T3           DECLINED INSUFFICIENT_FUNDS   0000000.00 00000000100.00",
                run(record("T3", "IBK", "SGD", 10000, 1_000000, 9999, 0, 0)));
    }

    @Test
    void dailyLimitUsesTheAmountBeforeFee() {
        // base 100.00 + used 900.00 = limit exactly: approved even though the fee pushes the debit over.
        assertEquals("T4           APPROVED OK                   0000001.00 00000000101.00",
                run(record("T4", "MOB", "USD", 10000, 1_000000, 1_000_000, 90000, 100000)));
    }

    @ParameterizedTest
    @CsvSource({
            "0,1000000,MOB,INVALID_AMOUNT",
            "100,0,MOB,INVALID_RATE",
            "0,0,ATM,INVALID_AMOUNT",
            "100,0,ATM,INVALID_RATE",
            "100,1000000,ATM,INVALID_CHANNEL",
            "100,1000000,mob,INVALID_CHANNEL",
    })
    void validationDeclinesInLegacyOrder(long amount, long fx, String channel, String reason) {
        String out = run(record("V", channel, "SGD", amount, fx, 1_000_000, 0, 1_000_000));
        assertEquals("V            DECLINED %-20s 0000000.00 00000000000.00".formatted(reason), out);
    }

    /** Expected lines recorded from legacy TRFCHK (GnuCOBOL 3.1.2) for out-of-range amounts. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "99999999999|200000000|MOB|SGD|A            APPROVED OK                   0000000.00 99999999998.00",
            "12345678901|987654321|MOB|SGD|B            APPROVED OK                   0000000.00 21932631122.51",
            "99999999999|100000001|MOB|SGD|D            APPROVED OK                   0000000.00 00000000998.99",
            "50000000000|300000000|MOB|SGD|E            APPROVED OK                   0000000.00 50000000000.00",
            "70000000000|1000000|WAL|EUR|F            APPROVED OK                   0500000.00 00700500000.00",
    })
    void dropsHighOrderDigitsLikeLegacy(long amount, long fx, String channel, String ccy, String legacy) {
        String txn = legacy.substring(0, 1);
        assertEquals(legacy, run(record(txn, channel, ccy, amount, fx, 9_999_999_999_999L, 0, 9_999_999_999_999L)));
    }

    @Test
    void storeTruncatesDecimalsAndHighOrderDigits() {
        assertEquals(new BigDecimal("1.99"), TransferCheck.store(new BigDecimal("1.999999"), 7));
        assertEquals(new BigDecimal("1.00"), TransferCheck.store(new BigDecimal("10000001.009"), 7));
    }

    @Test
    void parsesEveryField() {
        var r = TransferRequest.parse(
                "T26110000001C043615507MOBP6911286380002100013SGD00000340501001000000000000159849400000013448180000010000000");
        assertEquals("T26110000001", r.txnId());
        assertEquals("MOB", r.channel());
        assertEquals("P691128638", r.payeeId());
        assertEquals(21, r.payeeAgeHours());
        assertEquals(13, r.payeeTxnCount());
        assertEquals(new BigDecimal("3405.01"), r.amount());
        assertEquals(new BigDecimal("1.000000"), r.fxRate());
        assertEquals(new BigDecimal("15984.94"), r.availableBalance());
        assertEquals(new BigDecimal("13448.18"), r.dailyUsed());
        assertEquals(new BigDecimal("100000.00"), r.dailyLimit());
    }

    @Test
    void rejectsMalformedRecords() {
        String good = record("T", "MOB", "SGD", 100, 1_000000, 100, 0, 100);
        assertThrows(IllegalArgumentException.class, () -> TransferRequest.parse(good.substring(0, 60)));
        assertThrows(IllegalArgumentException.class, () -> TransferRequest.parse(good + "X"));
        assertThrows(IllegalArgumentException.class, () -> TransferRequest.parse(good.replace("SGD00", "SGD 0")));
    }

    @Test
    void bodyAllowsOptionalFinalNewlineAndCrlf() {
        String a = record("A", "MOB", "SGD", 100, 1_000000, 100, 0, 100);
        String b = record("B", "MOB", "SGD", 100, 1_000000, 100, 0, 100);
        assertEquals(2, Main.parseBody(a + "\n" + b).size());
        assertEquals(2, Main.parseBody(a + "\n" + b + "\n").size());
        assertEquals(2, Main.parseBody(a + "\r\n" + b + "\r\n").size());
        assertTrue(Main.parseBody("").isEmpty());
        var e = assertThrows(IllegalArgumentException.class, () -> Main.parseBody(a + "\n\n" + b));
        assertTrue(e.getMessage().startsWith("record 2:"), e.getMessage());
    }
}
