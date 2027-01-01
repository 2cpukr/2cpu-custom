package com.javaboard.sites.twocpu.spot;

import com.javaboard.sites.twocpu.token.TokenTestBase;
import com.javaboard.support.TestPictures;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

import java.io.ByteArrayOutputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** 배너 광고 판매 테스트의 바탕: 728×90 배너 그룹과 파는 자리, 화면이 보내는 그대로의 신청. */
abstract class SpotTestBase extends TokenTestBase {

    static final String API = "/api/admin/twocpu/spots";

    /** 신청에 넣을 광고 하나. */
    record Ad(long spot, LocalDate from, int weeks, String alt, byte[] picture, Long again) {

        static Ad of(long spot, LocalDate from, int weeks, String alt) {
            return new Ad(spot, from, weeks, alt, TestPictures.png(728, 90), null);
        }
    }

    @Autowired
    SpotSeats seats;

    abstract String admin();

    /** 배너와 그 자리는 함께 쓰는 사이트의 모든 화면에 나오므로 치웁니다. */
    @AfterAll
    void takeDown() {
        jdbcTemplate.update("UPDATE banners SET is_active = FALSE");
        jdbcTemplate.update("DELETE FROM banner_group_slots");
    }

    /** 이 자리에 걸린 배너 그룹을 만듭니다. */
    long group(String code, String slot) throws Exception {
        var made = sendJson("POST", "/api/admin/banner-groups", admin(), PASSWORD, """
                {"code":"%s","name":"그룹 %s","slots":["%s"],"active":true}""".formatted(code, code, slot));
        assertThat(made.statusCode()).as(made.body()).isEqualTo(201);
        return JsonPath.parse(made.body()).read("$.id", Long.class);
    }

    static String place(long group, String name, int won, int seats, boolean open) {
        return """
                {"groupId":%d,"name":"%s","width":728,"height":90,"weekWon":%d,"seats":%d,"open":%s}"""
                .formatted(group, name, won, seats, open);
    }

    long spot(long group, String name, int won, int seats) throws Exception {
        assertThat(press("/places", place(group, name, won, seats, true))).isEqualTo(204);
        return jdbcTemplate.queryForObject("SELECT id FROM twocpu_spots WHERE name = ?", Long.class, name);
    }

    int press(String path) throws Exception {
        return press(path, "{}");
    }

    int press(String path, String body) throws Exception {
        return sendJson("POST", API + path, admin(), PASSWORD, body).statusCode();
    }

    HttpResponse<String> apply(HttpClient client, String depositor, int total, Map<String, ?> more, Ad... ads) throws Exception {
        get(client, "/spots/apply");
        var body = new Multipart().field("depositor", depositor).field("total", total);
        more.forEach(body::field);
        for (int i = 0; i < ads.length; i++) {
            var at = "items[" + i + "].";
            body.field(at + "spotId", ads[i].spot()).field(at + "startsOn", ads[i].from()).field(at + "weeks", ads[i].weeks())
                    .field(at + "imageAlt", ads[i].alt()).field(at + "linkUrl", "shop.example.com/sale");
            if (ads[i].picture() != null) {
                body.file(at + "file", ads[i].picture());
            }
            if (ads[i].again() != null) {
                body.field(at + "again", ads[i].again());
            }
        }
        return send(client, "/spots/apply", body);
    }

    HttpResponse<String> send(HttpClient client, String path, Multipart body) throws Exception {
        return client.send(request(path).header("Accept", "application/json").header("X-XSRF-TOKEN", xsrfToken(client))
                .header(HttpHeaders.CONTENT_TYPE, "multipart/form-data; boundary=" + body.boundary).POST(body.publisher()).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    long member(String username, String nickname) {
        return members().member(username, PASSWORD, nickname).getId();
    }

    long order(long member) {
        return jdbcTemplate.queryForObject("SELECT max(id) FROM twocpu_spot_orders WHERE user_id = ?", Long.class, member);
    }

    List<Long> items(long order) {
        return jdbcTemplate.queryForList("SELECT id FROM twocpu_spot_items WHERE order_id = ? ORDER BY id", Long.class, order);
    }

    String status(long order) {
        return jdbcTemplate.queryForObject("SELECT status FROM twocpu_spot_orders WHERE id = ?", String.class, order);
    }

    Long banner(long item) {
        return jdbcTemplate.queryForObject("SELECT banner_id FROM twocpu_spot_items WHERE id = ?", Long.class, item);
    }

    String lastMessage(long member) {
        return jdbcTemplate.queryForObject("SELECT title || ': ' || content FROM messages WHERE receiver_id = ? ORDER BY id DESC LIMIT 1",
                String.class, member);
    }

    /** 이 신청을 시작한 지 오래된 것으로: 첫 광고가 {@code days}일 전에 시작했습니다. */
    void startedAgo(long item, int days) {
        jdbcTemplate.update("UPDATE twocpu_spot_items SET ends_on = DATEADD('DAY', DATEDIFF('DAY', starts_on, ?), ends_on), starts_on = ? WHERE id = ?",
                seats.today().minusDays(days), seats.today().minusDays(days), item);
    }

    static final class Multipart {

        private final String boundary = "----spot" + UUID.randomUUID();
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        Multipart field(String name, Object value) {
            text("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n");
            return this;
        }

        Multipart file(String name, byte[] content) {
            text("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"; filename=\"ad.png\"\r\nContent-Type: image/png\r\n\r\n");
            bytes.writeBytes(content);
            text("\r\n");
            return this;
        }

        private void text(String text) {
            bytes.writeBytes(text.getBytes(StandardCharsets.UTF_8));
        }

        HttpRequest.BodyPublisher publisher() {
            text("--" + boundary + "--\r\n");
            return HttpRequest.BodyPublishers.ofByteArray(bytes.toByteArray());
        }
    }
}
