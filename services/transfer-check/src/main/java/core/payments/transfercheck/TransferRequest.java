package core.payments.transfercheck;

import java.math.BigDecimal;

/**
 * One TRFREQ record (legacy/copybooks/TRFREQ.cpy), 107 bytes.
 * Amounts are unsigned display digits with implied decimals.
 */
public record TransferRequest(String txnId, String customerId, String channel, String payeeId,
                              int payeeAgeHours, int payeeTxnCount, String currency,
                              BigDecimal amount, BigDecimal fxRate, BigDecimal availableBalance,
                              BigDecimal dailyUsed, BigDecimal dailyLimit) {

    public static final int LENGTH = 107;

    public static TransferRequest parse(String line) {
        if (line.length() != LENGTH) {
            throw new IllegalArgumentException("record must be " + LENGTH + " bytes, got " + line.length());
        }
        return new TransferRequest(
                line.substring(0, 12),
                line.substring(12, 22),
                line.substring(22, 25),
                line.substring(25, 35),
                digits(line, 35, 40, "REQ-PAYEE-AGE-HRS").intValueExact(),
                digits(line, 40, 45, "REQ-PAYEE-TXN-CNT").intValueExact(),
                line.substring(45, 48),
                digits(line, 48, 59, "REQ-AMT").movePointLeft(2),
                digits(line, 59, 68, "REQ-FX-RATE").movePointLeft(6),
                digits(line, 68, 81, "REQ-AVAIL-BAL").movePointLeft(2),
                digits(line, 81, 94, "REQ-DAILY-USED").movePointLeft(2),
                digits(line, 94, 107, "REQ-DAILY-LIMIT").movePointLeft(2));
    }

    private static BigDecimal digits(String line, int from, int to, String field) {
        String s = line.substring(from, to);
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < '0' || s.charAt(i) > '9') {
                throw new IllegalArgumentException(field + " is not numeric: '" + s + "'");
            }
        }
        return new BigDecimal(s);
    }
}
