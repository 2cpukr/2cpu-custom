package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.Board;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static com.javaboard.support.TextOrder.inOrder;
import static org.assertj.core.api.Assertions.assertThat;

/** 판매자가 토큰을 사고 장터에 쓰는 것, 페이싱크의 입금 알림, 관리자 "장터 토큰". 아이디는 "tkw-"로 시작합니다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TokenWebTest extends TokenTestBase {

    private static final String ADMIN = "tkw-admin";
    private static final String API = "/api/admin/twocpu/tokens/";

    private Board market;

    @BeforeAll
    void seed() {
        market = market("tkw");
        menuAdmin(ADMIN, PASSWORD);
    }

    private long write(HttpClient client, String title) throws Exception {
        var path = "/boards/tkw_market/write";
        var to = location(submitForm(client, path, path, Map.of("title", title, "content", "장터 글의 본문")));
        return Long.parseLong(to.replaceAll(".*/boards/tkw_market/(\\d+).*", "$1"));
    }

    private HttpClient admin() throws Exception {
        var client = browser();
        assertThat(submitLogin(client, ADMIN_LOGIN, ADMIN, PASSWORD).statusCode()).isEqualTo(302);
        return client;
    }

    private int post(HttpClient admin, String path, String json) throws Exception {
        var response = admin.send(request(API + path).header("Content-Type", "application/json").header("X-XSRF-TOKEN", xsrfToken(admin))
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(json)).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        return response.statusCode();
    }

    @Test
    void aSellerPaysWithTokensAndWithPointsOnceTheyAreTooFew() throws Exception {
        long seller = seller("tkw-writer", "토큰판매자");
        var client = signedIn("tkw-writer");
        var form = "/boards/tkw_market/write";
        assertThat(page(client, form)).as("nobody is urged to buy").satisfies(inOrder("post-cost", "토큰이 없어 ", "포인트 1,000점", "을 씁니다.", "post-send"))
                .doesNotContain("/my/tokens/buy");
        give(seller, 2);
        assertThat(page(client, form)).satisfies(inOrder("post-cost", "토큰 1개", "를 씁니다. 남은 토큰 2개", "post-send"));

        long post = write(client, "서버 팝니다");
        assertThat(ledger.balance(seller)).isEqualTo(1);
        var relist = "/boards/tkw_market/" + post + "/relist";
        submitForm(client, relist, relist, Map.of("title", "서버 팝니다", "content", "장터 글의 본문"));
        assertThat(ledger.balance(seller)).isZero();
        assertThat(points(seller)).as("points are not touched").isEqualTo(5000);
        write(client, "포인트로 씀");
        assertThat(points(seller)).isEqualTo(4000);
        assertThat(page(client, "/my/tokens")).satisfies(inOrder("남은 토큰", "0개", "중고장터 끌어 올리기", "-1", "중고장터 글쓰기", "-1", "시험", "+2"));

        siteSettings().set(TokenSettings.PER_POST.key(), 3);
        give(seller, 2);
        assertThat(page(client, form)).as("never split").contains("토큰이 모자라 ").contains("포인트 1,000점");
        write(client, "모자라서 포인트로");
        assertThat(ledger.balance(seller)).isEqualTo(2);
        assertThat(points(seller)).isEqualTo(3000);
        siteSettings().set(TokenSettings.PER_POST.key(), 1);
    }

    /** 글쓰기를 누를 때 알리고, 주소로 바로 들어와도 쓰기 화면을 열지 않음. 사라는 말은 없음. */
    @Test
    void whoHasTooFewOfBothIsToldBeforeWriting() throws Exception {
        long seller = seller("tkw-short", "모자란판매자");
        var client = signedIn("tkw-short");
        var form = "/boards/tkw_market/write";
        jdbcTemplate.update("UPDATE users SET points = 300 WHERE id = ?", seller);
        assertThat(asked(client, form).body()).isEqualTo("{\"reason\":\"글 하나에 토큰 1개나 포인트 1,000점이 듭니다.\","
                + "\"then\":\"지금 토큰 0개, 포인트 300점이 있습니다.\"}");
        var refused = get(client, form);
        assertThat(refused.statusCode()).isEqualTo(403);
        assertThat(refused.body()).contains("지금 토큰 0개, 포인트 300점이 있습니다.").doesNotContain("토큰 사기");
        give(seller, 1);
        assertThat(asked(client, form).statusCode()).as("a token pays").isEqualTo(204);

        members().member("tkw-poor", PASSWORD, "모자란회원");
        var other = signedIn("tkw-poor");
        jdbcTemplate.update("UPDATE users SET points = 300 WHERE username = 'tkw-poor'");
        assertThat(asked(other, form).body()).as("no seller hears of tokens").contains("글 하나에 포인트 1,000점이", "지금 300점이")
                .doesNotContain("토큰");
    }

    private HttpResponse<String> asked(HttpClient client, String path) throws Exception {
        return client.send(request(path + "?refusal").build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void whoIsNoSellerPaysPointsAndSeesNoTokens() throws Exception {
        long buyer = members().member("tkw-buyer", PASSWORD, "토큰없는회원").getId();
        jdbcTemplate.update("UPDATE users SET points = 5000 WHERE id = ?", buyer);
        var client = signedIn("tkw-buyer");
        assertThat(page(client, "/my/points")).doesNotContain("/my/tokens");
        assertThat(get(client, "/my/tokens").statusCode()).isEqualTo(404);
        assertThat(get(client, "/my/tokens/buy").statusCode()).isEqualTo(404);
        give(buyer, 5);
        assertThat(page(client, "/my/tokens")).as("tokens given before are still seen").contains("5개").doesNotContain("토큰 사기");
        write(client, "일반 회원 글");
        assertThat(ledger.balance(buyer)).as("only sellers use them").isEqualTo(5);
        assertThat(points(buyer)).isEqualTo(4000);
    }

    @Test
    void anOrderWaitsUntilItsDepositArrivesAndIsPaidOnce() throws Exception {
        long seller = seller("tkw-payer", "입금판매자");
        var client = signedIn("tkw-payer");
        assertThat(page(client, "/my/points")).satisfies(inOrder("/my/points", "/my/tokens", "토큰"));
        assertThat(page(client, "/my/tokens/buy")).contains("50개", "50,000원", "200,000원", "90%");
        assertThat(submitForm(client, "/my/tokens/buy", "/my/tokens/buy", Map.of("tokens", 50, "depositor", " ")).body())
                .contains("입금자 이름을 입력하세요.");
        assertThat(submitForm(client, "/my/tokens/buy", "/my/tokens/buy", Map.of("tokens", 7, "depositor", "서버나라")).body())
                .contains("살 토큰을 다시 고르세요.");
        var order = buy(client, seller, 50, "서버나라");
        assertThat(page(client, "/my/tokens/buy")).satisfies(inOrder("입금을 기다리고 있습니다", "50,000원", "국민은행 000000-00-000000", "서버나라", "까지", "신청 취소"));
        assertThat(page(client, "/my/tokens")).contains("입금 안내");

        assertThat(hook(deposited("trx_a", "서버 나라", 40_000)).statusCode()).isEqualTo(204);
        assertThat(ledger.balance(seller)).as("another amount").isZero();
        var right = deposited("trx_b", "서버 나라", 50_000);
        assertThat(hook(right).statusCode()).isEqualTo(204);
        assertThat(hook(right).statusCode()).as("told again").isEqualTo(204);
        assertThat(hook(deposited("trx_c", "서버나라", 50_000)).statusCode()).isEqualTo(204);
        assertThat(ledger.balance(seller)).isEqualTo(50);
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(TokenOrder.Status.AUTO);
        assertThat(page(client, "/my/tokens")).contains("토큰 구매 50,000원", "토큰 사기");
        assertThat(messages(seller)).as("told once").singleElement().asString()
                .startsWith("토큰이 들어왔습니다").contains("입금 50,000원", "토큰 50개", "남은 토큰은 50개");
        assertThat(deposits.findAll().stream().filter(each -> each.getStatus() == TokenDeposit.Status.WAITING).map(TokenDeposit::getExternalId))
                .contains("trx_a", "trx_c").doesNotContain("trx_b");
    }

    @Test
    void aCanceledOrLateOrderIsNotPaidByItself() throws Exception {
        long seller = seller("tkw-late", "늦은판매자");
        var client = signedIn("tkw-late");
        buy(client, seller, 50, "늦은입금");
        assertThat(location(submitForm(client, "/my/tokens/buy", "/my/tokens/buy/cancel", Map.of()))).isEqualTo("/my/tokens");
        hook(deposited("trx_canceled", "늦은입금", 50_000));
        var order = buy(client, seller, 100, "늦은입금");
        jdbcTemplate.update("UPDATE twocpu_token_orders SET expires_at = ? WHERE id = ?",
                java.sql.Timestamp.from(Instant.now().minus(Duration.ofDays(2))), order.getId());
        hook(deposited("trx_late", "늦은입금", 100_000));
        assertThat(ledger.balance(seller)).isZero();
        assertThat(page(admin(), "/admin/twocpu-tokens")).contains("기한이 지난 신청", "기한 지남");
    }

    @Test
    void whatPaySyncDidNotSignIsRefusedAndOtherNewsIsLeftAlone() throws Exception {
        var body = deposited("trx_forged", "아무개", 50_000);
        assertThat(send(request("/hooks/paysync").POST(java.net.http.HttpRequest.BodyPublishers.ofString(body))).statusCode()).isEqualTo(401);
        assertThat(hook(body, Instant.now(), body + " ").statusCode()).isEqualTo(401);
        assertThat(hook(body, Instant.now().minusSeconds(600), body).statusCode()).isEqualTo(401);
        assertThat(deposits.existsByExternalId("trx_forged")).isFalse();
        assertThat(hook("{\"id\":\"evt_1\",\"type\":\"invoice.paid\",\"data\":{}}").statusCode()).isEqualTo(204);
        assertThat(hook("not json").statusCode()).isEqualTo(400);
        assertThat(hook("{\"type\":\"transaction.created\",\"data\":{\"id\":\"trx_minus\",\"amount\":-1}}").statusCode()).isEqualTo(400);
    }

    @Test
    void anAdministratorHandlesWhatDidNotMatch() throws Exception {
        long seller = seller("tkw-assign", "골라준판매자");
        var client = signedIn("tkw-assign");
        var order = buy(client, seller, 50, "골라줄이름");
        hook(deposited("trx_assign", "골라줄이름", 45_000));
        hook(deposited("trx_dismiss", "남의돈", 3_000));
        long wrong = id("trx_assign");
        var admin = admin();
        var screen = page(admin, "/admin/twocpu-tokens");
        assertThat(screen).contains("골라줄이름", "신청은 50,000원", "남의돈", "같은 이름의 신청이 없음", "입금 확인")
                .contains("골라준판매자").doesNotContain("/orders/" + order.getId() + "/personal");
        assertThat(page(admin, "/admin/dashboard")).contains("장터 토큰 입금");

        assertThat(post(admin, "deposits/" + wrong + "/assign", "{\"orderId\":" + order.getId() + ",\"tokens\":45}")).isEqualTo(200);
        assertThat(ledger.balance(seller)).isEqualTo(45);
        assertThat(auditOf("TWOCPU_TOKEN_ASSIGN")).contains("tokens=45").doesNotContain("골라");
        assertThat(post(admin, "deposits/" + wrong + "/assign", "{\"orderId\":" + order.getId() + ",\"tokens\":45}")).isEqualTo(409);
        assertThat(post(admin, "orders/" + order.getId() + "/confirm", "")).as("paid already").isEqualTo(409);
        assertThat(post(admin, "deposits/" + id("trx_dismiss") + "/dismiss", "")).isEqualTo(204);
        assertThat(page(admin, "/admin/twocpu-tokens")).doesNotContain("남의돈", "골라줄이름").contains("관리자가 처리");

        var second = buy(client, seller, 100, "통장에서봄");
        assertThat(post(admin, "orders/" + second.getId() + "/confirm", "")).as("without PaySync").isEqualTo(200);
        assertThat(ledger.balance(seller)).isEqualTo(145);
        assertThat(messages(seller)).hasSize(2).last().asString().contains("입금 100,000원", "토큰 100개", "남은 토큰은 145개");

        noLongerSeller(seller);
        assertThat(page(admin, "/admin/twocpu-tokens")).as("not a seller any more")
                .doesNotContain("골라준판매자").contains("/orders/" + second.getId() + "/personal", "지금 판매자가 아닌 회원의 닉네임은");
        assertThat(post(admin, "orders/" + second.getId() + "/personal", "")).isEqualTo(200);
        assertThat(page(admin, "/admin/twocpu-tokens")).as("opened for an hour").contains("골라준판매자")
                .doesNotContain("/orders/" + second.getId() + "/personal");
    }

    private List<String> messages(long member) {
        return jdbcTemplate.queryForList("SELECT title || ': ' || content FROM messages WHERE receiver_id = ? ORDER BY id", String.class, member);
    }

    private void expired(TokenOrder order, int daysAgo) {
        jdbcTemplate.update("UPDATE twocpu_token_orders SET expires_at = ? WHERE id = ?",
                java.sql.Timestamp.from(Instant.now().minus(Duration.ofDays(daysAgo))), order.getId());
    }

    /** 신청 표에서 이 신청의 단추들. */
    private String buttons(HttpClient admin, TokenOrder order) throws Exception {
        var html = page(admin, "/admin/twocpu-tokens");
        int row = html.indexOf("data-personal-row=\"" + order.getId() + "\"");
        return html.substring(html.lastIndexOf("<tr", row), html.indexOf("</tr>", row));
    }

    @Test
    void anExpiredOrderIsStillConfirmedOrTakenAway() throws Exception {
        long seller = seller("tkw-expired", "기한지난판매자");
        var client = signedIn("tkw-expired");
        var admin = admin();
        var paid = buy(client, seller, 50, "제때보낸이름");
        assertThat(buttons(admin, paid)).contains("confirm-order").doesNotContain("drop-order");
        assertThat(post(admin, "orders/" + paid.getId() + "/drop", "")).as("the member may still pay").isEqualTo(409);
        expired(paid, 2);
        assertThat(buttons(admin, paid)).contains("기한 지남", "제때보낸이름", "confirm-order", "drop-order");
        assertThat(post(admin, "orders/" + paid.getId() + "/confirm", "")).isEqualTo(200);
        assertThat(ledger.balance(seller)).isEqualTo(50);

        var unpaid = buy(client, seller, 100, "안보낸이름");
        expired(unpaid, 31);
        assertThat(buttons(admin, unpaid)).contains("기한 지남").doesNotContain("안보낸이름", "confirm-order", "drop-order");
        expired(unpaid, 29);
        assertThat(post(admin, "orders/" + unpaid.getId() + "/drop", "")).isEqualTo(204);
        assertThat(auditOf("TWOCPU_TOKEN_DROP")).contains(String.valueOf(unpaid.getId())).doesNotContain("안보낸이름");
        assertThat(buttons(admin, unpaid)).contains("취소").doesNotContain("confirm-order", "drop-order");
        assertThat(post(admin, "orders/" + unpaid.getId() + "/confirm", "")).isEqualTo(409);
        assertThat(ledger.balance(seller)).isEqualTo(50);
    }

    @Test
    void anAdministratorGivesAndTakesTokensButNoMoreThanThereAre() throws Exception {
        long seller = seller("tkw-grant", "받을판매자");
        var admin = admin();
        assertThat(post(admin, "grants", grant(10))).isEqualTo(200);
        assertThat(post(admin, "grants", grant(-4))).isEqualTo(200);
        assertThat(post(admin, "grants", grant(-7))).isEqualTo(409);
        assertThat(post(admin, "grants", grant(0))).isEqualTo(400);
        assertThat(post(admin, "grants", grant(TokenSettings.MOST_TOKENS + 1))).isEqualTo(400);
        assertThat(ledger.balance(seller)).isEqualTo(6);
        assertThat(auditOf("TWOCPU_TOKEN_GRANT")).contains("tokens=-4").doesNotContain("환불");
        assertThat(page(signedIn("tkw-grant"), "/my/tokens")).satisfies(inOrder("6개", "환불", "-4", "환불", "+10"));
    }

    private String auditOf(String action) {
        return jdbcTemplate.queryForMap("SELECT * FROM admin_audit_logs WHERE action = ? ORDER BY id DESC LIMIT 1", action).toString();
    }

    private static String grant(int tokens) {
        return "{\"nickname\":\"받을판매자\",\"tokens\":%d,\"reason\":\"환불\"}".formatted(tokens);
    }

    private long id(String externalId) {
        return deposits.findAll().stream().filter(each -> each.getExternalId().equals(externalId)).findFirst().orElseThrow().getId();
    }

    @Test
    void nothingIsSoldWithoutAnAccount() throws Exception {
        seller("tkw-closed", "못사는판매자");
        siteSettings().put(TokenSettings.ACCOUNT_KEY, "");
        try {
            var client = signedIn("tkw-closed");
            assertThat(page(client, "/my/tokens")).contains("내역이 없습니다.").doesNotContain("토큰 사기");
            assertThat(get(client, "/my/tokens/buy").statusCode()).isEqualTo(404);
            assertThat(page(client, "/boards/tkw_market/write")).contains("토큰이 없어 ").doesNotContain("/my/tokens/buy");
            assertThat(page(admin(), "/admin/twocpu-tokens")).contains("token-closed");
        } finally {
            siteSettings().put(TokenSettings.ACCOUNT_KEY, "국민은행 000000-00-000000 투씨피유");
        }
    }
}
