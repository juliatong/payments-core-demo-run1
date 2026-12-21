package core.payments.transfercheck;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The transfer check, as legacy TRFCHK does it: validate, price, then check funds
 * and the daily limit. Every COMPUTE in TRFCHK has no ROUNDED and no ON SIZE ERROR,
 * so each result keeps only the decimals and integer digits its field has.
 *
 * One rule TRFCHK does not have, off unless switched on (PAY-4):
 * NEW_PAYEE_COOLING holds a transfer that would be approved when it is the first
 * to a payee added less than 24 hours ago and is above SGD 2,000.
 */
public final class TransferCheck {

    // Field sizes from legacy/copybooks/TRFWORK.cpy.
    private static final int BASE_AMT_DIGITS = 11;   // WS-BASE-AMT   S9(11)V99
    private static final int FEE_DIGITS = 7;         // WS-FEE        S9(7)V99
    private static final int TOTAL_DEBIT_DIGITS = 11; // WS-TOTAL-DEBIT S9(11)V99
    private static final int PROJ_USED_DIGITS = 11;  // WS-PROJ-USED  S9(11)V99

    private static final BigDecimal FEE_RATE_WALLET = new BigDecimal("0.0150");
    private static final BigDecimal FEE_RATE_OTHER = new BigDecimal("0.0100");

    static final int COOLING_HOURS = 24;
    static final BigDecimal COOLING_THRESHOLD_SGD = new BigDecimal("2000.00");

    /** The check exactly as TRFCHK does it, with every new rule off. */
    public TransferResponse check(TransferRequest req) {
        return check(req, false);
    }

    public TransferResponse check(TransferRequest req, boolean newPayeeCooling) {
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
        } else if (newPayeeCooling && isFirstLargeTransferToNewPayee(req, base)) {
            decision = "HELD";
            reason = "NEW_PAYEE_COOLING";
        } else {
            decision = "APPROVED";
            reason = "OK";
        }
        return new TransferResponse(req.txnId(), decision, reason, fee, total);
    }

    /** The amount is compared in SGD, before the FX fee. */
    private static boolean isFirstLargeTransferToNewPayee(TransferRequest req, BigDecimal baseSgd) {
        return req.payeeTxnCount() == 0
                && req.payeeAgeHours() < COOLING_HOURS
                && baseSgd.compareTo(COOLING_THRESHOLD_SGD) > 0;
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
