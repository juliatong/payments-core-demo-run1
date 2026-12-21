package core.payments.transfercheck;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Transfer-check service, replacing legacy TRFCHK.
 * POST /trfchk with TRFREQ records (one per line) returns one TRFRSP record per line.
 * GET /health returns ok.
 * Config: PORT (default 8080); RULES_FILE (default /config/transfer-check-rules.properties),
 * the per-cell rule switches, read on every request. The cell comes from X-Cell.
 */
public final class Main {

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        var check = new TransferCheck();
        var rules = new RuleSwitches(Path.of(
                System.getenv().getOrDefault("RULES_FILE", "/config/transfer-check-rules.properties")));

        var server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/health", ex -> reply(ex, 200, "ok\n"));
        server.createContext("/trfchk", ex -> {
            if (!"POST".equals(ex.getRequestMethod()) || !"/trfchk".equals(ex.getRequestURI().getPath())) {
                reply(ex, 404, "not found\n");
                return;
            }
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1);
            List<TransferRequest> requests;
            try {
                requests = parseBody(body);
            } catch (IllegalArgumentException e) {
                reply(ex, 400, e.getMessage() + "\n");
                return;
            }
            boolean newPayeeCooling = rules.isOn(RuleSwitches.NEW_PAYEE_COOLING, ex.getRequestHeaders().getFirst("X-Cell"));
            var out = new StringBuilder();
            for (var req : requests) {
                out.append(check.check(req, newPayeeCooling).format()).append('\n');
            }
            reply(ex, 200, out.toString());
        });
        server.start();
        System.out.printf("transfer-check: listening on %d%n", port);
    }

    /** One record per line; a final newline is optional. The whole request is rejected if any record is malformed. */
    static List<TransferRequest> parseBody(String body) {
        var requests = new ArrayList<TransferRequest>();
        if (body.isEmpty()) {
            return requests;
        }
        String[] lines = body.split("\n", -1);
        int count = body.endsWith("\n") ? lines.length - 1 : lines.length;
        for (int i = 0; i < count; i++) {
            String line = lines[i].endsWith("\r") ? lines[i].substring(0, lines[i].length() - 1) : lines[i];
            try {
                requests.add(TransferRequest.parse(line));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("record " + (i + 1) + ": " + e.getMessage());
            }
        }
        return requests;
    }

    static void reply(HttpExchange ex, int status, String body) {
        try (ex) {
            byte[] bytes = body.getBytes(StandardCharsets.ISO_8859_1);
            ex.getResponseHeaders().set("Content-Type", "text/plain");
            ex.getResponseHeaders().set("X-Served-By", "transfer-check");
            ex.sendResponseHeaders(status, bytes.length);
            ex.getResponseBody().write(bytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private Main() {
    }
}
