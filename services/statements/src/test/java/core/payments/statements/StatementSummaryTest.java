package core.payments.statements;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatementSummaryTest {

    @Test
    void parsesAStmtgenLine() {
        var s = StatementSummary.parse("A000000101 00004 00000000250.75 00000001200.00");
        assertEquals("A000000101", s.account());
        assertEquals(4, s.transactions());
        assertEquals(new BigDecimal("250.75"), s.totalDebits());
        assertEquals(new BigDecimal("1200.00"), s.totalCredits());
    }

    @Test
    void rendersJsonWithAmountsAsStrings() {
        var s = StatementSummary.parse("A000000101 00004 00000000250.75 00000001200.00");
        assertEquals("{\"account\":\"A000000101\",\"transactions\":4,"
                + "\"totalDebits\":\"250.75\",\"totalCredits\":\"1200.00\"}", s.toJson());
    }

    @Test
    void rejectsShortLines() {
        assertThrows(IllegalArgumentException.class, () -> StatementSummary.parse("A000000101"));
    }

    @Test
    void storeLoadsTheSampleFile() throws Exception {
        var store = SummaryStore.load(Path.of("src/test/resources/stmt-summary-sample.dat"));
        assertEquals(3, store.size());
        assertTrue(store.find("A000000102").isPresent());
        assertTrue(store.find("A999999999").isEmpty());
    }
}
