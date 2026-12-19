package com.javaboard.sites.twocpu.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * javaboard(코어)와 이 저장소를 합친 앱을 띄워 HTTP로 화면을 받는 테스트의 바탕. DB는 메모리 H2
 * (src/test/resources/config/application.yml). 같은 설정의 테스트 클래스는 컨텍스트와 DB를 함께 쓰므로 클래스마다 다른 아이디를 씁니다.
 * javaboard의 WebIntegrationTest 중 여기서 쓰는 몇 가지만 둡니다(테스트 기반 공용화는 뒤로 미룸, javaboard docs/review 01 R06).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class SiteWebTest {

    private static final Pattern FORM_CSRF = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");

    @LocalServerPort
    protected int port;

    /** 쿠키를 기억하고 다른 주소로 따라가지 않는 브라우저. */
    protected static HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    protected HttpResponse<String> get(HttpClient client, String path) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "text/html").timeout(Duration.ofSeconds(10)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /** 회원 로그인 화면(/login)에서 로그인하고, 첫 화면으로 보내지는지 확인합니다. */
    protected void loginMember(HttpClient client, String username, String password) throws IOException, InterruptedException {
        signIn(client, "/login", username, password, "/");
    }

    /** 관리자 로그인 화면(/admin/login)에서 로그인하고, 대시보드로 보내지는지 확인합니다(OTP를 아직 정하지 않은 관리자). */
    protected void loginAdmin(HttpClient client, String username, String password) throws IOException, InterruptedException {
        signIn(client, "/admin/login", username, password, "/admin/dashboard");
    }

    private void signIn(HttpClient client, String form, String username, String password, String landing)
            throws IOException, InterruptedException {
        var page = get(client, form);
        var csrf = FORM_CSRF.matcher(page.body());
        if (!csrf.find()) {
            throw new IllegalStateException("No CSRF field on " + form);
        }
        var fields = new LinkedHashMap<String, String>();
        fields.put("username", username);
        fields.put("password", password);
        fields.put("_csrf", csrf.group(1));
        var answer = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + form))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(fields))).build(), HttpResponse.BodyHandlers.ofString());
        var target = answer.headers().firstValue("Location").orElse("");
        if (answer.statusCode() != 302 || !URI.create(target).getPath().equals(landing)) {
            throw new IllegalStateException("Sign-in failed: " + answer.statusCode() + " " + target);
        }
    }

    private static String form(Map<String, String> fields) {
        return fields.entrySet().stream()
                .map(field -> URLEncoder.encode(field.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(field.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    /** html에서 id가 {@code id}인 요소가 시작하는 곳부터 {@code end}(처음 나오는 닫는 태그)까지. */
    protected static String part(String html, String id, String end) {
        var start = html.indexOf("id=\"" + id + "\"");
        if (start < 0) {
            throw new AssertionError("No id=\"" + id + "\" in the page");
        }
        return html.substring(start, html.indexOf(end, start));
    }
}
