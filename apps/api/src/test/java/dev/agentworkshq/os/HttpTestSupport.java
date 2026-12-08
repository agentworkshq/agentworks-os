package dev.agentworkshq.os;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Calls a running server over the network, for what depends on the server itself: cookies and the
 * headers of a proxy.
 */
public abstract class HttpTestSupport {

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    protected HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return send(request(path));
    }

    /** The headers come as pairs of name and value. */
    protected HttpResponse<String> post(String path, String json, String... headers)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = request(path)
                .header("Content-Type", "application/json")
                .header("Cookie", "XSRF-TOKEN=test-token")
                .header("X-XSRF-TOKEN", "test-token")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (headers.length > 0) {
            request.headers(headers);
        }
        return send(request);
    }

    protected static String signup(String email) {
        return """
                {"name": "Jane", "email": "%s", "password": "correct-horse-battery", "orgName": "Acme"}"""
                .formatted(email);
    }

    protected static String login(String email) {
        return """
                {"email": "%s", "password": "correct-horse-battery"}""".formatted(email);
    }

    protected static String setCookie(HttpResponse<?> response, String name) {
        return response.headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith(name + "="))
                .reduce((first, last) -> last)
                .orElseThrow(() -> new AssertionError("No cookie " + name));
    }

    /** Signs up, logs in and checks whether both cookies are marked Secure. */
    protected void assertCookiesSecure(boolean secure, String email, String... headers) throws Exception {
        assertThat(post("/api/auth/signup", signup(email), headers).statusCode()).isEqualTo(201);
        HttpResponse<String> response = post("/api/auth/login", login(email), headers);
        assertThat(response.statusCode()).isEqualTo(200);
        for (String name : new String[] {"JSESSIONID", "XSRF-TOKEN"}) {
            assertThat(setCookie(response, name).contains("Secure")).as(name).isEqualTo(secure);
        }
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
