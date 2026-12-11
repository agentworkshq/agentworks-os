package dev.agentworkshq.os.ai;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A local server that stands in for the AI provider. It is started once per test run; each test sets what it
 * answers and reads what it was sent.
 */
public final class FakeGroq {

    /** A key and a text that must never show up in a response or a log. */
    public static final String KEY = "gsk_test_SECRET_KEY_0123456789";
    public static final String PROVIDER_TEXT = "PROVIDER-ERROR-TEXT-98765";

    public static final String ANSWER = """
            {"choices": [{"message": {"role": "assistant", "content": "pong"}}],
             "usage": {"prompt_tokens": 12, "completion_tokens": 3}}""";

    public record Received(String path, String authorization, String body) {}

    private static final FakeGroq INSTANCE = start();

    private final HttpServer server;
    private final List<Received> received = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile String body = ANSWER;
    private volatile Map<String, String> headers = Map.of();
    private volatile long delayMillis;

    private FakeGroq(HttpServer server) {
        this.server = server;
    }

    public static FakeGroq get() {
        return INSTANCE;
    }

    private static FakeGroq start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            FakeGroq fake = new FakeGroq(server);
            server.createContext("/", fake::handle);
            // A slow answer must not hold up the next request, so every request gets its own thread.
            server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(runnable -> {
                Thread thread = new Thread(runnable, "fake-groq");
                thread.setDaemon(true);
                return thread;
            }));
            server.start();
            return fake;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/openai/v1";
    }

    /** Back to a normal answer, and forget what was received. */
    public void reset() {
        status = 200;
        body = ANSWER;
        headers = Map.of();
        delayMillis = 0;
        received.clear();
    }

    public void reply(int httpStatus, String responseBody) {
        this.status = httpStatus;
        this.body = responseBody;
    }

    /** An answer with this text as the content of the message. */
    public void answer(String content) {
        reply(200, "{\"choices\": [{\"message\": {\"content\": " + quote(content)
                + "}}], \"usage\": {\"prompt_tokens\": 12, \"completion_tokens\": 3}}");
    }

    public void header(String name, String value) {
        this.headers = Map.of(name, value);
    }

    public void delay(long millis) {
        this.delayMillis = millis;
    }

    public List<Received> received() {
        return received;
    }

    private static String quote(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                default -> out.append(c < 0x20 ? String.format("\\u%04x", (int) c) : String.valueOf(c));
            }
        }
        return out.append('"').toString();
    }

    private void handle(HttpExchange exchange) throws IOException {
        String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        received.add(new Received(exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Authorization"), requestBody));
        try {
            if (delayMillis > 0) {
                Thread.sleep(delayMillis);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        if (status == 401) {
            exchange.getResponseHeaders().set("WWW-Authenticate", "Bearer");
        }
        headers.forEach((name, value) -> exchange.getResponseHeaders().set(name, value));
        try {
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        } catch (IOException e) {
            // The client gave up, as in the timeout test.
        }
    }
}
