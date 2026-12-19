package core.payments.statements;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * Statements service.
 * GET /statements/{account} returns the account's latest summary as JSON.
 * GET /health returns ok.
 * Config: STMT_SUMMARY_FILE (required), PORT (default 8080).
 */
public final class Main {

    public static void main(String[] args) throws IOException {
        var store = SummaryStore.load(Path.of(System.getenv("STMT_SUMMARY_FILE")));
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));

        var server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/health", ex -> reply(ex, 200, "text/plain", "ok\n"));
        server.createContext("/statements/", ex -> {
            String account = ex.getRequestURI().getPath().substring("/statements/".length());
            store.find(account).ifPresentOrElse(
                    s -> reply(ex, 200, "application/json", s.toJson()),
                    () -> reply(ex, 404, "application/json", "{\"error\":\"account not found\"}"));
        });
        server.start();
        System.out.printf("statements: %d accounts loaded, listening on %d%n", store.size(), port);
    }

    static void reply(HttpExchange ex, int status, String type, String body) {
        try (ex) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", type);
            ex.getResponseHeaders().set("X-Served-By", "statements");
            ex.sendResponseHeaders(status, bytes.length);
            ex.getResponseBody().write(bytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private Main() {
    }
}
