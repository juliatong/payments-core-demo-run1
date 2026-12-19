package core.payments.statements;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Loads the STMTGEN summary file once and answers lookups by account. */
public final class SummaryStore {

    private final Map<String, StatementSummary> byAccount;

    private SummaryStore(Map<String, StatementSummary> byAccount) {
        this.byAccount = byAccount;
    }

    public static SummaryStore load(Path file) throws IOException {
        try (var lines = Files.lines(file)) {
            return new SummaryStore(lines
                    .filter(l -> !l.isBlank())
                    .map(StatementSummary::parse)
                    .collect(Collectors.toUnmodifiableMap(StatementSummary::account, Function.identity())));
        }
    }

    public Optional<StatementSummary> find(String account) {
        return Optional.ofNullable(byAccount.get(account));
    }

    public int size() {
        return byAccount.size();
    }
}
