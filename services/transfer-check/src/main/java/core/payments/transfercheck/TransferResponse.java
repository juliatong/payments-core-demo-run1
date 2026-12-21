package core.payments.transfercheck;

import java.math.BigDecimal;

/** One TRFRSP record (legacy/copybooks/TRFRSP.cpy), 68 bytes. */
public record TransferResponse(String txnId, String decision, String reason, BigDecimal fee, BigDecimal totalDebit) {

    public String format() {
        return "%-12s %-8s %-20s %s %s".formatted(txnId, decision, reason, edited(fee, 7), edited(totalDebit, 11));
    }

    /** PIC 9(n).99: zero-padded, unsigned. */
    private static String edited(BigDecimal value, int intDigits) {
        String plain = value.abs().setScale(2).toPlainString();
        return "0".repeat(intDigits + 3 - plain.length()) + plain;
    }
}
