package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.Board;
import com.javaboard.support.InParallel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static com.javaboard.support.TextOrder.inOrder;
import static org.assertj.core.api.Assertions.assertThat;

/** 판매자가 토큰으로 자기 글을 장터 맨 위에 광고함: 사기와 늘리기, 끝날 때의 셈, 관리자가 내리기. 아이디는 "tkt-"로 시작합니다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MarketTopWebTest extends TokenTestBase {

    private static final String ADMIN = "tkt-admin";
    private static final String LIST = "/boards/tkt_market";

    @Autowired
    private MarketTopRepository tops;
    @Autowired
    private TopJobs jobs;
    @Autowired
    private TokenRetention retention;
    @Autowired
    private TokenMemberCleaner cleaner;

    private Board market;

    @BeforeAll
    void seed() {
        market = market("tkt");
        menuAdmin(ADMIN, PASSWORD);
        clear();
    }

    @AfterEach
    void clear() {
        transaction.executeWithoutResult(status -> tops.deleteAll(tops.findAll()));
        siteSettings().set(TokenSettings.TOP_WEEK.key(), 5);
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 3);
        siteSettings().set(TokenSettings.TOP_DISCOUNT.key(), 20);
    }

    private long write(HttpClient client, String title) throws Exception {
        var to = location(submitForm(client, LIST + "/write", LIST + "/write", Map.of("title", title, "content", "장터 글의 본문")));
        return Long.parseLong(to.replaceAll(".*/boards/tkt_market/(\\d+).*", "$1"));
    }

    private static String top(long post) {
        return TopController.path("tkt_market", post);
    }

    private static String post(long post) {
        return LIST + "/" + post;
    }

    private MarketTop topOf(long post) {
        return tops.findByArticleIdAndEndedAtIsNullOrderById(post).getFirst();
    }

    private MarketTop ended(MarketTop top) {
        var found = tops.findById(top.getId()).orElseThrow();
        assertThat(found.getEndedAt()).isNotNull();
        return found;
    }

    /** 판매자, 글 하나, 그 글의 단독 광고. */
    private record Selling(long member, HttpClient client, long post) {
    }

    private Selling advertised(String username, String nickname) throws Exception {
        return advertised(username, nickname, true);
    }

    private Selling advertised(String username, String nickname, boolean alone) throws Exception {
        var member = seller(username, nickname);
        var client = signedIn(username);
        long post = write(client, nickname + " 판매 글");
        give(member, 20);
        assertThat(location(submitForm(client, top(post), top(post), Map.of("alone", alone)))).isEqualTo(post(post));
        return new Selling(member, client, post);
    }

    private void passed(MarketTop top, Duration time) {
        jdbcTemplate.update("UPDATE twocpu_market_tops SET starts_at = ?, ends_at = ? WHERE id = ?",
                Timestamp.from(top.getStartsAt().minus(time)), Timestamp.from(top.getEndsAt().minus(time)), top.getId());
    }

    @Test
    void aSellerAdvertisesAPostForAWeekAndExtendsIt() throws Exception {
        var member = seller("tkt-seller", "광고판매자");
        var client = signedIn("tkt-seller");
        long post = write(client, "광고할 서버");
        assertThat(page(client, post(post))).satisfies(inOrder("끌어 올리기", top(post), "광고하기"));
        assertThat(page(client, top(post))).contains("토큰이 모자랍니다.", "/my/tokens/buy").doesNotContain("토큰 4개로");
        assertThat(submitForm(client, top(post), top(post), Map.of()).body()).contains("role=\"alert\"", "토큰이 모자랍니다.");
        give(member, 4);
        assertThat(page(client, top(post))).satisfies(inOrder("장터 맨 위에 광고하기", "광고할 서버", "1주 (", "남은 토큰", "4개", "지금 광고", "단독 0개, 공유 0개",
                "자리 3개", "공유", "4개", "20% 할인", "disabled", "단독", "토큰이 모자랍니다.", "5개", "토큰 4개로 광고하기"));
        give(member, 9);
        assertThat(page(client, top(post))).contains("한 자리에 1주 내내 보입니다.");
        assertThat(location(submitForm(client, top(post), top(post), Map.of("alone", true)))).isEqualTo(post(post));
        assertThat(ledger.balance(member)).isEqualTo(8);
        submitForm(client, top(post), top(post), Map.of("alone", true));
        assertThat(ledger.balance(member)).as("sent twice").isEqualTo(8);

        seller("tkt-reader", "광고구경꾼");
        var reader = signedIn("tkt-reader");
        assertThat(page(reader, LIST)).satisfies(inOrder("id=\"top-" + post + "\"", "paid-mark", "광고", "광고할 서버", "id=\"post-" + post + "\""));
        assertThat(page(reader, LIST + "?general=true")).as("일반판매").contains("id=\"top-" + post + "\"").doesNotContain("id=\"post-" + post + "\"");
        assertThat(page(reader, post(post))).doesNotContain(top(post));

        assertThat(page(client, post(post))).satisfies(inOrder("광고 늘리기", "광고 중, ", "까지"));
        assertThat(page(client, top(post))).satisfies(inOrder("장터 광고 늘리기", "방법", "단독", "토큰 5개로 1주 늘리기"));
        var until = topOf(post).getEndsAt();
        submitForm(client, top(post), top(post), Map.of("until", until.toEpochMilli(), "alone", false));
        submitForm(client, top(post), top(post), Map.of("until", until.toEpochMilli()));
        assertThat(topOf(post).getEndsAt()).isEqualTo(until.plus(MarketTop.WEEK));
        assertThat(topOf(post).getTokens()).isEqualTo(10);
        assertThat(ledger.balance(member)).as("extended the way it was bought").isEqualTo(3);
        assertThat(page(client, "/my/tokens")).satisfies(inOrder("광고 1주 늘리기(단독)", "-5", "광고 1주(단독)", "-5"));
    }

    @Test
    void onlyTheSellerOfAnOpenPostAdvertisesIt() throws Exception {
        var selling = advertised("tkt-owner", "글주인");
        seller("tkt-stranger", "남의판매자");
        var stranger = signedIn("tkt-stranger");
        assertThat(get(stranger, top(selling.post())).statusCode()).isEqualTo(403);
        assertThat(location(get(browser(), top(selling.post())))).contains("/login");

        members().member("tkt-plain", PASSWORD, "일반회원광고");
        jdbcTemplate.update("UPDATE users SET points = 5000 WHERE username = 'tkt-plain'");
        var plain = signedIn("tkt-plain");
        long own = write(plain, "일반 회원 글");
        assertThat(page(plain, post(own))).doesNotContain("광고하기");
        assertThat(get(plain, top(own)).statusCode()).isEqualTo(403);

        siteSettings().set(TokenSettings.TOP_WEEK.key(), 0);
        assertThat(page(selling.client(), post(selling.post()))).doesNotContain("광고 늘리기");
        assertThat(get(selling.client(), top(selling.post())).statusCode()).isEqualTo(409);
        assertThat(page(selling.client(), LIST)).as("what is paid goes on").contains("id=\"top-" + selling.post() + "\"");
    }

    @Test
    void onePlaceIsLeftToShareAndTheOthersAreSoldOnce() throws Exception {
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 2);
        var alone = advertised("tkt-alone", "단독광고");
        var second = seller("tkt-second", "둘째단독");
        var client = signedIn("tkt-second");
        long post = write(client, "둘째 단독 글");
        give(second, 20);
        assertThat(page(client, top(post))).contains("단독 예약", "부터 보입니다.");
        assertThat(submitForm(client, top(post), top(post), Map.of("alone", true)).body()).contains("단독 자리가 찼습니다.");
        assertThat(ledger.balance(second)).isEqualTo(20);

        var one = advertised("tkt-one", "첫공유", false);
        var two = advertised("tkt-two", "둘째공유", false);
        assertThat(ledger.balance(one.member())).as("20% off").isEqualTo(16);
        var list = page(client, LIST);
        assertThat(list).contains("id=\"top-" + alone.post() + "\"");
        assertThat(list.split("id=\"top-", -1)).as("one of the two that share").hasSize(3);
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 3);
        assertThat(page(client, LIST)).contains("id=\"top-" + one.post() + "\"", "id=\"top-" + two.post() + "\"");

        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 2);
        passed(topOf(alone.post()), MarketTop.WEEK);
        assertThat(location(submitForm(client, top(post), top(post), Map.of("alone", true)))).as("free again").isEqualTo(post(post));
        assertThat(ledger.balance(alone.member())).as("nothing back at the end").isEqualTo(15);
    }

    @Test
    void withOnePlaceEveryoneShares() throws Exception {
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 1);
        siteSettings().set(TokenSettings.TOP_DISCOUNT.key(), 0);
        var member = seller("tkt-single", "한자리판매자");
        var client = signedIn("tkt-single");
        long post = write(client, "한 자리 장터 글");
        give(member, 20);
        assertThat(page(client, top(post))).contains("토큰 5개로 광고하기").doesNotContain("value=\"true\"", "할인");
        assertThat(submitForm(client, top(post), top(post), Map.of("alone", true)).body()).contains("단독 자리가 찼습니다.");
    }

    /** 단독 자리가 하나인 장터에서 그 자리를 쓰는 광고와, 다음을 예약하려는 판매자의 글. */
    private Selling waiting(String username, String nickname) throws Exception {
        var member = seller(username, nickname);
        var client = signedIn(username);
        long post = write(client, nickname + " 판매 글");
        give(member, 20);
        return new Selling(member, client, post);
    }

    private String starts(Selling next) throws Exception {
        var form = page(next.client(), top(next.post()));
        assertThat(form).contains("name=\"reserve\"");
        return form.replaceAll("(?s).*name=\"reserve\" value=\"(\\d+)\".*", "$1");
    }

    private void reserve(Selling next) throws Exception {
        assertThat(location(submitForm(next.client(), top(next.post()), top(next.post()), Map.of("alone", true, "reserve", starts(next)))))
                .isEqualTo(post(next.post()));
    }

    @Test
    void theNextAloneIsReservedAndBeginsByItself() throws Exception {
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 2);
        var now = advertised("tkt-now", "지금단독");
        var next = waiting("tkt-next", "다음단독");
        assertThat(page(next.client(), top(next.post()))).contains("단독 예약", "토큰 5개로 예약하기");
        reserve(next);
        assertThat(ledger.balance(next.member())).isEqualTo(15);
        assertThat(page(next.client(), post(next.post()))).satisfies(inOrder("광고 예약", "부터 단독 광고"));
        assertThat(page(next.client(), top(next.post()))).satisfies(inOrder("단독 광고 예약", "부터 1주", "5개", "예약 취소"));
        assertThat(page(next.client(), LIST)).as("not yet").doesNotContain("id=\"top-" + next.post() + "\"");

        assertThat(page(now.client(), top(now.post()))).contains("다음 예약이 있어 늘릴 수 없습니다.").doesNotContain("1주 늘리기</");
        submitForm(now.client(), top(now.post()), top(now.post()), Map.of("until", topOf(now.post()).getEndsAt().toEpochMilli()));
        assertThat(ledger.balance(now.member())).isEqualTo(15);

        long other = write(next.client(), "예약한 사람의 다른 글");
        var second = submitForm(next.client(), top(other), top(other), Map.of("alone", true, "reserve", Instant.now().plus(Duration.ofDays(60)).toEpochMilli()));
        assertThat(second.body()).contains("예약은 한 사람에 하나입니다.");

        jobs.run();
        assertThat(topOf(next.post()).isWaiting()).isTrue();
        submitForm(now.client(), post(now.post()), post(now.post()) + "/market-status", Map.of("status", "SOLD"));
        jobs.run();
        assertThat(topOf(next.post()).running(Instant.now())).as("earlier than promised").isTrue();
        assertThat(topOf(next.post()).getEndsAt()).isAfter(Instant.now().plus(Duration.ofDays(6)));
        assertThat(page(next.client(), LIST)).contains("id=\"top-" + next.post() + "\"");
        assertThat(messages(next.member())).isEqualTo(1);
        assertThat(ledger.balance(next.member())).as("paid once; the other post cost one").isEqualTo(14);
    }

    @Test
    void aReservationThatCannotBeginIsPaidBack() throws Exception {
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 2);
        var now = advertised("tkt-full", "자리찬단독");
        var canceling = waiting("tkt-cancel", "취소할판매자");
        reserve(canceling);
        assertThat(get(now.client(), top(canceling.post())).statusCode()).isEqualTo(403);
        submitForm(canceling.client(), top(canceling.post()), top(canceling.post()) + "/cancel", Map.of());
        assertThat(ledger.balance(canceling.member())).isEqualTo(20);

        reserve(canceling);
        submitForm(canceling.client(), post(canceling.post()), post(canceling.post()) + "/market-status", Map.of("status", "SOLD"));
        assertThat(ledger.balance(canceling.member())).as("sold before it began").isEqualTo(20);

        var hidden = waiting("tkt-hidden", "숨긴판매자");
        reserve(hidden);
        jdbcTemplate.update("UPDATE articles SET is_secret = TRUE WHERE id = ?", hidden.post());
        passed(topOf(now.post()), MarketTop.WEEK);
        jobs.run();
        assertThat(ledger.balance(hidden.member())).isEqualTo(20);
        assertThat(messages(hidden.member())).isEqualTo(1);
        assertThat(tops.findByEndedAtIsNullOrderById()).isEmpty();
    }

    @Test
    void reservationsGoWhenNoPlaceIsSoldAlone() throws Exception {
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 2);
        advertised("tkt-keeps", "계속단독");
        var next = waiting("tkt-noplace", "자리없는예약");
        reserve(next);
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 1);
        jobs.run();
        assertThat(ledger.balance(next.member())).isEqualTo(20);
    }

    @Test
    void reservingAndCancelingInParallelPaysOnce() throws Exception {
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 2);
        advertised("tkt-busy", "바쁜단독");
        var next = waiting("tkt-presses", "여러번누른이");
        var starts = starts(next);
        InParallel.run(4, n -> submitForm(next.client(), top(next.post()), top(next.post()), Map.of("alone", true, "reserve", starts)));
        assertThat(ledger.balance(next.member())).isEqualTo(15);
        var cancel = top(next.post());
        InParallel.run(4, n -> submitForm(next.client(), post(next.post()), cancel + "/cancel", Map.of()));
        assertThat(ledger.balance(next.member())).isEqualTo(20);
    }

    @Test
    void oneIsTakenDownOnceInParallel() throws Exception {
        var selling = advertised("tkt-downs", "함께내릴이");
        var admin = browser();
        submitLogin(admin, ADMIN_LOGIN, ADMIN, PASSWORD);
        var id = topOf(selling.post()).getId();
        assertThat(InParallel.run(3, n -> end(admin, id))).containsOnlyOnce(200);
        assertThat(ledger.balance(selling.member())).isEqualTo(20);
    }

    @Test
    void whatIsOverIsEnded() throws Exception {
        var selling = advertised("tkt-over", "끝난광고");
        var top = topOf(selling.post());
        passed(top, MarketTop.WEEK);
        assertThat(page(selling.client(), post(selling.post()))).contains("광고하기");
        jobs.run();
        assertThat(ended(top).getEndedAt()).isEqualTo(ended(top).getEndsAt());
        assertThat(ended(top).getPlace()).isNull();
        assertThat(ledger.balance(selling.member())).isEqualTo(15);
    }

    @Test
    void endingTheTradeOrDeletingThePostEndsIt() throws Exception {
        var sold = advertised("tkt-sold", "판판매자");
        var top = topOf(sold.post());
        submitForm(sold.client(), post(sold.post()), post(sold.post()) + "/market-status", Map.of("status", "SOLD"));
        ended(top);
        assertThat(ledger.balance(sold.member())).as("nothing back").isEqualTo(15);

        var gone = advertised("tkt-gone", "지운판매자");
        top = topOf(gone.post());
        submitForm(gone.client(), post(gone.post()), post(gone.post()) + "/delete", Map.of());
        ended(top);
        assertThat(ledger.balance(gone.member())).isEqualTo(15);
    }

    @Test
    void aPostPutUpAgainTakesItAlong() throws Exception {
        var selling = advertised("tkt-relist", "올린판매자");
        var top = topOf(selling.post());
        var relist = post(selling.post()) + "/relist";
        var to = location(submitForm(selling.client(), relist, relist, Map.of("title", "새로 올린 서버", "content", "장터 글의 본문")));
        long next = Long.parseLong(to.replaceAll(".*/(\\d+).*", "$1"));
        assertThat(topOf(next).getId()).isEqualTo(top.getId());
        assertThat(page(selling.client(), LIST)).contains("id=\"top-" + next + "\"").doesNotContain("id=\"top-" + selling.post() + "\"");
    }

    @Test
    void aSellerIsToldOnceADayBefore() throws Exception {
        var selling = advertised("tkt-told", "알릴판매자");
        jobs.run();
        assertThat(messages(selling.member())).isZero();
        passed(topOf(selling.post()), Duration.ofDays(6).plusMinutes(1));
        jobs.run();
        jobs.run();
        assertThat(messages(selling.member())).isEqualTo(1);
    }

    private long messages(long member) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM messages WHERE receiver_id = ?", Long.class, member);
    }

    @Test
    void anAdministratorTakesOneDown() throws Exception {
        var selling = advertised("tkt-down", "내릴판매자");
        var admin = browser();
        assertThat(submitLogin(admin, ADMIN_LOGIN, ADMIN, PASSWORD).statusCode()).isEqualTo(302);
        assertThat(page(admin, "/admin/twocpu-tokens")).satisfies(inOrder("지금 광고 1개", "자리 3개 (단독은 2개까지)", "단독 5개, 공유 4개 (20% 할인)", "내릴판매자 판매 글", "단독", "data-tokens=\"5\"", "내리기", "신청과 내역"));
        var id = topOf(selling.post()).getId();
        assertThat(end(admin, id)).isEqualTo(200);
        assertThat(end(admin, id)).isEqualTo(409);
        assertThat(ledger.balance(selling.member())).as("a moment of a week is rounded in the seller's favour").isEqualTo(20);
        assertThat(messages(selling.member())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs WHERE action = 'TWOCPU_TOKEN_TOP_END'", Long.class)).isEqualTo(1);
        assertThat(page(admin, "/admin/twocpu-tokens")).contains("지금 광고 0개").doesNotContain("내리기</button>\n                        </td>");
    }

    private int end(HttpClient admin, long id) throws Exception {
        return admin.send(request("/api/admin/twocpu/tokens/tops/" + id + "/end").header("X-XSRF-TOKEN", xsrfToken(admin))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    @Test
    void oneWeekIsPaidOnceInParallel() throws Exception {
        var member = seller("tkt-twice", "두번판매자");
        var client = signedIn("tkt-twice");
        long post = write(client, "두 번 누른 글");
        give(member, 20);
        page(client, top(post));
        InParallel.run(4, n -> submitForm(client, top(post), top(post), Map.of()));
        assertThat(ledger.balance(member)).isEqualTo(16);
        assertThat(tops.findByArticleIdAndEndedAtIsNullOrderById(post)).hasSize(1);
    }

    @Test
    void onePlaceIsSoldOnceInParallel() throws Exception {
        siteSettings().set(TokenSettings.TOP_SLOTS.key(), 2);
        var clients = new HttpClient[3];
        var posts = new long[3];
        for (int i = 0; i < 3; i++) {
            give(seller("tkt-race" + i, "겨룬판매자" + i), 20);
            clients[i] = signedIn("tkt-race" + i);
            posts[i] = write(clients[i], "겨루는 글 " + i);
            page(clients[i], top(posts[i]));
        }
        InParallel.run(3, n -> submitForm(clients[n], top(posts[n]), top(posts[n]), Map.of("alone", true)));
        assertThat(tops.findByBoardIdAndPlaceIsNotNull(market.getId())).hasSize(1);
        assertThat(jdbcTemplate.queryForObject("SELECT SUM(a.balance) FROM twocpu_token_accounts a JOIN users u ON u.id = a.user_id WHERE u.username LIKE 'tkt-race%'",
                Long.class)).as("only one paid; writing took one each").isEqualTo(52);
    }

    @Test
    void whatEndedLongAgoIsForgotten() throws Exception {
        var top = topOf(advertised("tkt-old", "옛날광고").post());
        passed(top, Duration.ofDays(120));
        jobs.run();
        var running = advertised("tkt-long", "긴긴광고");
        retention.run();
        assertThat(tops.existsById(top.getId())).isFalse();
        assertThat(tops.count()).isEqualTo(1);
        transaction.executeWithoutResult(status -> cleaner.clean(running.member()));
        assertThat(tops.count()).isZero();
    }
}
