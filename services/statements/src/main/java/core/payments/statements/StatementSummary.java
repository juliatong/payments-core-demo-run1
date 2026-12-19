package core.payments.statements;

import java.math.BigDecimal;

/**
 * One account's line from the nightly STMTGEN summary file.
 * Layout: account X(10), sp, count 9(5), sp, debits 9(11).99, sp, credits 9(11).99.
 */
public record StatementSummary(String account, int transactions,
                               BigDecimal totalDebits, BigDecimal totalCredits) {

    static final int LENGTH = 46;

    public static StatementSummary parse(String line) {
        if (line.length() < LENGTH) {
            throw new IllegalArgumentException("summary line too short: " + line.length());
        }
        return new StatementSummary(
                line.substring(0, 10).trim(),
                Integer.parseInt(line.substring(11, 16)),
                new BigDecimal(line.substring(17, 31)),
                new BigDecimal(line.substring(32, 46)));
    }

    public String toJson() {
        return "{\"account\":\"%s\",\"transactions\":%d,\"totalDebits\":\"%s\",\"totalCredits\":\"%s\"}"
                .formatted(account, transactions, totalDebits.toPlainString(), totalCredits.toPlainString());
    }
}
