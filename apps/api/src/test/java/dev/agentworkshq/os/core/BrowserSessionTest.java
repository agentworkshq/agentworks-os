package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.agentworkshq.os.TestcontainersConfiguration;
import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * Drives a running server the way a browser does, with real cookies and without any test support for
 * sessions or CSRF tokens.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.health.mail.enabled=false")
@Import(TestcontainersConfiguration.class)
class BrowserSessionTest {

    private static final String SIGNUP = """
            {"name": "Browser", "email": "browser@example.com", "password": "correct-horse-battery",
             "orgName": "Browser Org"}""";
    private static final String LOGIN = """
            {"email": "browser@example.com", "password": "correct-horse-battery"}""";

    private final CookieManager cookies = new CookieManager();
    private final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();

    @LocalServerPort
    private int port;

    @Test
    void signupLoginAndLogout() throws Exception {
        // The first call is refused, and already hands out the CSRF token.
        assertThat(get("/api/auth/me").statusCode()).isEqualTo(401);
        String firstToken = cookie("XSRF-TOKEN");
        assertThat(firstToken).isNotBlank();

        assertThat(post("/api/auth/signup", SIGNUP).statusCode()).isEqualTo(201);

        HttpResponse<String> login = post("/api/auth/login", LOGIN);
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(login.headers().allValues("Set-Cookie"))
                .filteredOn(value -> value.startsWith("JSESSIONID="))
                .singleElement().asString()
                .contains("HttpOnly", "SameSite=Lax");
        assertThat(cookie("XSRF-TOKEN")).isNotBlank().isNotEqualTo(firstToken);
        assertThat(get("/api/auth/me").statusCode()).isEqualTo(200);

        String sessionId = cookie("JSESSIONID");
        assertThat(post("/api/auth/logout", "").statusCode()).isEqualTo(204);
        assertThat(get("/api/auth/me").statusCode()).isEqualTo(401);

        // The old session id is useless, and logging in again needs no extra request.
        assertThat(HttpClient.newHttpClient().send(
                request("/api/auth/me").header("Cookie", "JSESSIONID=" + sessionId).build(),
                HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(401);
        assertThat(post("/api/auth/login", LOGIN).statusCode()).isEqualTo(200);
        assertThat(cookie("JSESSIONID")).isNotEqualTo(sessionId);
    }

    @Test
    void tokenMustMatchTheCookie() throws Exception {
        get("/api/auth/me");

        HttpResponse<String> response = client.send(request("/api/auth/login")
                        .header("Content-Type", "application/json")
                        .header("X-XSRF-TOKEN", "forged")
                        .POST(HttpRequest.BodyPublishers.ofString(LOGIN))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.body()).contains("\"errorCode\":\"E004\"", "\"path\":\"/api/auth/login\"");
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return client.send(request(path).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        return client.send(request(path)
                        .header("Content-Type", "application/json")
                        .header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"))
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private String cookie(String name) {
        return cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals(name))
                .map(HttpCookie::getValue)
                .findFirst()
                .orElse("");
    }
}
