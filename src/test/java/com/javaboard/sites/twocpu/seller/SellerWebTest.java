package com.javaboard.sites.twocpu.seller;

import com.javaboard.sites.twocpu.token.TokenSettings;
import com.javaboard.sites.twocpu.token.TokenTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.net.http.HttpClient;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 판매자 신청부터 승인·거절·넣기·빼기까지, 회원과 관리자의 화면으로. 아이디는 "slw-"로 시작합니다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SellerWebTest extends TokenTestBase {

    private static final String ADMIN = "slw-admin";
    private static final String API = "/api/admin/twocpu/sellers";

    @BeforeAll
    void seed() {
        market("slw");
        menuAdmin(ADMIN, PASSWORD);
    }

    private long member(String username, String nickname) {
        return members().member(username, PASSWORD, nickname).getId();
    }

    private HttpClient applied(String username, String goods) throws Exception {
        var client = signedIn(username);
        assertThat(location(submitForm(client, "/seller", "/seller", Map.of("goods", goods)))).isEqualTo("/seller");
        return client;
    }

    private int press(String path) throws Exception {
        return press(path, "{}");
    }

    private int press(String path, String body) throws Exception {
        return sendJson("POST", API + path, ADMIN, PASSWORD, body).statusCode();
    }

    private String adminPage() throws Exception {
        var client = browser();
        login(client, ADMIN, PASSWORD);
        return page(client, "/admin/twocpu-sellers");
    }

    /** 이 회원 줄의 단추들까지. */
    private String row(long member) throws Exception {
        var html = adminPage();
        int url = html.indexOf("data-id=\"" + member + "\"");
        assertThat(url).as("the member is on the screen").isPositive();
        return html.substring(html.lastIndexOf("<tr", url), html.indexOf("</tr>", url));
    }

    private String status(long member) {
        return jdbcTemplate.queryForObject("SELECT status FROM twocpu_seller_requests WHERE user_id = ?", String.class, member);
    }

    private String lastMessage(long member) {
        return jdbcTemplate.queryForObject("SELECT title || ': ' || content FROM messages WHERE receiver_id = ? ORDER BY id DESC LIMIT 1",
                String.class, member);
    }

    @Test
    void theGuideTellsTheMarketsOwnRulesToEveryone() throws Exception {
        assertThat(page(browser(), "/seller")).contains("빈번하게 파는 회원", "를 체크한 회원에게는 글이 보이지 않습니다.", "값은 새 글과 같습니다.", "글 하나에 토큰 1개, 1,000원입니다.",
                "거래를 끝내도 낸 포인트의 20%를 돌려받지 않습니다.", "/login?next=/seller").doesNotContain("name=\"goods\"");
    }

    @Test
    void approvingMakesTheMemberASellerWhoMayBuyTokens() throws Exception {
        long member = member("slw-good", "승인받을회원");
        assertThat(get(signedIn("slw-good"), "/my/tokens/buy").statusCode()).isEqualTo(404);
        var client = applied("slw-good", "서버와 네트워크 장비");
        assertThat(page(client, "/seller")).contains("승인되면 쪽지로 알려 드립니다.", "신청 취소").doesNotContain("name=\"goods\"");
        assertThat(row(member)).contains("승인", "거절", "서버와 네트워크 장비", "승인받을회원").doesNotContain("전에 판매자였음");

        assertThat(press("/" + member + "/approve")).isEqualTo(204);
        assertThat(jdbcTemplate.queryForList("SELECT target_id FROM admin_audit_logs WHERE action = 'TWOCPU_SELLER_APPROVE'", String.class))
                .contains(String.valueOf(member));
        assertThat(lastMessage(member)).startsWith("장터 판매자가 되었습니다").contains("토큰 사기");
        assertThat(page(client, "/seller")).contains("이미 판매자입니다.", "/my/tokens/buy");
        assertThat(page(client, "/my/tokens/buy")).contains("살 토큰");
        var link = "<a href=\"/seller\" class=\"hover:text-indigo-700\">slw 판매자</a>";
        assertThat(page(client, "/")).as("the group in the login box leads to the guide").contains("<li>" + link + "</li>");
        assertThat(page(client, "/my/profile")).contains("class=\"my-who-group\">" + link);
        assertThat(row(member)).contains("신청 승인", "빼기").doesNotContain("서버와 네트워크 장비");
        assertThat(jdbcTemplate.queryForObject("SELECT goods FROM twocpu_seller_requests WHERE user_id = ?", String.class, member)).isNull();
        assertThat(press("/" + member + "/approve")).as("already handled").isEqualTo(409);
    }

    @Test
    void aRefusedMemberAppliesAgainAfterThirtyDays() throws Exception {
        long member = member("slw-no", "신청거절회원");
        var client = signedIn("slw-no");
        var openTab = filledIn(client, "/seller", Map.of("goods", "노트북"));
        assertThat(location(postForm(client, "/seller", openTab))).isEqualTo("/seller");
        assertThat(press("/" + member + "/refuse")).isEqualTo(204);
        assertThat(lastMessage(member)).contains("승인되지 않았습니다", "30일 뒤에");
        assertThat(page(client, "/seller")).contains("부터 다시 신청할 수 있습니다.").doesNotContain("name=\"goods\"");
        assertThat(location(postForm(client, "/seller", openTab))).isEqualTo("/seller");
        assertThat(status(member)).isEqualTo("REFUSED");
        jdbcTemplate.update("UPDATE twocpu_seller_requests SET changed_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(31))), member);
        applied("slw-no", "노트북");
        assertThat(row(member)).contains("노트북");
    }

    @Test
    void aRemovedSellerMayApplyAgainAndIsKnownAsOne() throws Exception {
        long member = member("slw-back", "다시들어올회원");
        var client = signedIn("slw-back");
        var openTab = filledIn(client, "/seller", Map.of("goods", "서버"));
        assertThat(press("", "{\"nickname\":\"다시들어올회원\"}")).isEqualTo(204);
        assertThat(press("", "{\"nickname\":\"다시들어올회원\"}")).as("already a seller").isEqualTo(409);
        give(member, 12);
        jdbcTemplate.update("INSERT INTO twocpu_token_orders (user_id, tokens, amount, depositor, status, created_at, expires_at, paid_at)"
                + " VALUES (?, 10, 10000, '이름', 'MANUAL', ?, ?, ?)", member, now(0), now(0), now(8));
        assertThat(row(member)).contains("관리자가 넣음", "data-tokens=\"12\"", "data-refund=\"9000\"");

        assertThat(location(submitForm(client, "/my/tokens/buy", "/my/tokens/buy", Map.of("tokens", 50, "depositor", "다시들어올"))))
                .isEqualTo("/my/tokens/buy");
        assertThat(press("/" + member + "/remove")).isEqualTo(204);
        assertThat(lastMessage(member)).startsWith("장터 판매자에서 빠졌습니다")
                .contains("남은 토큰 12개", "9,000원", "받을 계좌를 운영자에게", "토큰 신청은 취소했습니다");
        assertThat(jdbcTemplate.queryForList("SELECT status FROM twocpu_token_orders WHERE user_id = ? ORDER BY id", String.class, member))
                .as("the account is no longer shown").containsExactly("MANUAL", "CANCELED");
        assertThat(get(client, "/my/tokens/buy").statusCode()).isEqualTo(404);
        assertThat(press("/" + member + "/remove")).isEqualTo(409);
        assertThat(location(postForm(client, "/seller", openTab))).isEqualTo("/seller");
        assertThat(page(client, "/seller")).contains("승인되면 쪽지로 알려 드립니다.");
        assertThat(row(member)).contains("전에 판매자였음", "서버");
        assertThat(location(submitForm(client, "/seller", "/seller/cancel", Map.of()))).isEqualTo("/seller");
        assertThat(status(member)).as("taking it back does not hide that").isEqualTo("REMOVED");
        applied("slw-back", "서버");
        assertThat(row(member)).contains("전에 판매자였음");
        assertThat(press("/" + member + "/approve")).isEqualTo(204);
        assertThat(row(member)).contains("seller-row", "신청 승인");
        assertThat(press("/" + member + "/remove")).isEqualTo(204);
        assertThat(press("", "{\"nickname\":\"다시들어올회원\"}")).isEqualTo(204);
        assertThat(page(client, "/seller")).contains("이미 판매자입니다.");
    }

    @Test
    void aRemovedSellerWithoutTokensIsToldOnlyThat() throws Exception {
        long member = member("slw-plain", "토큰없이빠질회원");
        assertThat(press("", "{\"nickname\":\"토큰없이빠질회원\"}")).isEqualTo(204);
        assertThat(press("/" + member + "/remove")).isEqualTo(204);
        assertThat(lastMessage(member)).contains("판매자 안내에서 신청").doesNotContain("토큰", "입금");
    }

    private static Timestamp now(int daysAgo) {
        return Timestamp.from(Instant.now().minus(Duration.ofDays(daysAgo)));
    }

    @Test
    void aMemberTakesTheApplicationBack() throws Exception {
        long member = member("slw-undo", "취소할회원");
        var client = applied("slw-undo", "모니터");
        assertThat(location(submitForm(client, "/seller", "/seller/cancel", Map.of()))).isEqualTo("/seller");
        assertThat(page(client, "/seller")).contains("name=\"goods\"");
        assertThat(press("/" + member + "/approve")).isEqualTo(409);
        assertThat(submitForm(client, "/seller", "/seller", Map.of("goods", " ")).body()).contains("파는 물건을 입력하세요.");
    }

    /** 판매자는 사업자라 신청 표와 판매자 표 모두 닉네임이 그대로 보이고 "개인정보 보기"가 없음. */
    @Test
    void sellersAreNamedInFull() throws Exception {
        long member = member("slw-named", "이름볼회원");
        applied("slw-named", "키보드");
        assertThat(row(member)).contains("request-row", ">이름볼회원</span>");
        assertThat(press("/" + member + "/approve")).isEqualTo(204);
        assertThat(row(member)).contains("seller-row", ">이름볼회원</td>");
        assertThat(adminPage()).doesNotContain("개인정보 보기", "가려서 보입니다");
    }

    @Test
    void theGuideDoesNotNameTokensThatAreNotSold() throws Exception {
        siteSettings().put(TokenSettings.ACCOUNT_KEY, "");
        try {
            assertThat(page(browser(), "/seller")).doesNotContain("토큰");
        } finally {
            siteSettings().put(TokenSettings.ACCOUNT_KEY, "국민은행 000000-00-000000 투씨피유");
        }
    }
}
