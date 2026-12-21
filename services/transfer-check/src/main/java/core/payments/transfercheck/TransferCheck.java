package core.payments.transfercheck;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The transfer check, as legacy TRFCHK does it: validate, price, then check funds
 * and the daily limit. Every COMPUTE in TRFCHK has no ROUNDED and no ON SIZE ERROR,
 * so each result keeps only the decimals and integer digits its field has.
 */
public final class TransferCheck {

    // Field sizes from legacy/copybooks/TRFWORK.cpy.
    private static final int BASE_AMT_DIGITS = 11;   // WS-BASE-AMT   S9(11)V99
    private static final int FEE_DIGITS = 7;         // WS-FEE        S9(7)V99
    private static final int TOTAL_DEBIT_DIGITS = 11; // WS-TOTAL-DEBIT S9(11)V99
    private static final int PROJ_USED_DIGITS = 11;  // WS-PROJ-USED  S9(11)V99

    private static final BigDecimal FEE_RATE_WALLET = new BigDecimal("0.0150");
    private static final BigDecimal FEE_RATE_OTHER = new BigDecimal("0.0100");

    public TransferResponse check(TransferRequest req) {
        String invalid = validate(req);
        if (invalid != null) {
            return new TransferResponse(req.txnId(), "DECLINED", invalid, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        BigDecimal base = store(req.amount().multiply(req.fxRate()), BASE_AMT_DIGITS);
        BigDecimal feeRate = "SGD".equals(req.currency()) ? BigDecimal.ZERO
                : "WAL".equals(req.channel()) ? FEE_RATE_WALLET : FEE_RATE_OTHER;
        BigDecimal fee = store(base.multiply(feeRate), FEE_DIGITS);
        BigDecimal total = store(base.add(fee), TOTAL_DEBIT_DIGITS);
        BigDecimal projUsed = store(req.dailyUsed().add(base), PROJ_USED_DIGITS);

        String decision;
        String reason;
        if (total.compareTo(req.availableBalance()) > 0) {
            decision = "DECLINED";
            reason = "INSUFFICIENT_FUNDS";
        } else if (projUsed.compareTo(req.dailyLimit()) > 0) {
            decision = "DECLINED";
            reason = "DAILY_LIMIT";
        } else {
            decision = "APPROVED";
            reason = "OK";
        }
        return new TransferResponse(req.txnId(), decision, reason, fee, total);
    }

    private static String validate(TransferRequest req) {
        if (req.amount().signum() == 0) {
            return "INVALID_AMOUNT";
        }
        if (req.fxRate().signum() == 0) {
            return "INVALID_RATE";
        }
        return switch (req.channel()) {
            case "MOB", "IBK", "WAL" -> null;
            default -> "INVALID_CHANNEL";
        };
    }

    /** Store into PIC S9(intDigits)V99 the way COBOL does without ROUNDED or ON SIZE ERROR. */
    static BigDecimal store(BigDecimal value, int intDigits) {
        BigDecimal truncated = value.setScale(2, RoundingMode.DOWN);
        BigDecimal modulus = BigDecimal.TEN.pow(intDigits);
        return truncated.remainder(modulus);
    }
}
