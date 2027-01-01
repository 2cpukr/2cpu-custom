package com.javaboard.sites.twocpu.spot;

import com.javaboard.support.TestPictures;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.net.http.HttpClient;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 배너 광고를 고르는 것부터 승인, 입금, 게시, 내리기까지, 회원과 관리자의 화면으로. 아이디는 "spw-"로 시작합니다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpotWebTest extends SpotTestBase {

    private static final String ACCOUNT = "국민은행 000000-00-000000 배너";

    private long group;
    private long top;
    private long side;

    @Override
    String admin() {
        return "spw-admin";
    }

    @BeforeAll
    void seed() throws Exception {
        market("spw"); // 장터 토큰의 계좌는 따로
        siteSettings().put(SpotSettings.ACCOUNT_KEY, ACCOUNT);
        menuAdmin(admin(), PASSWORD);
        group = group("spw_top", "HOME_TOP");
        top = spot(group, "첫 화면 위", 70000, 2);
        side = spot(group("spw_side", "SIDEBAR_BOTTOM"), "옆 아래", 30000, 2);
    }

    private LocalDate day(int after) {
        return seats.today().plusDays(after);
    }

    private HttpClient applied(String username, int total, Map<String, ?> more, Ad... ads) throws Exception {
        var client = signedIn(username);
        var answer = apply(client, username, total, more, ads);
        assertThat(answer.statusCode()).as(answer.body()).isEqualTo(204);
        return client;
    }

    private String adminPage() throws Exception {
        var client = browser();
        login(client, admin(), PASSWORD);
        return page(client, "/admin/twocpu-spots");
    }

    @Test
    void visitorsSeeThePricesButNoCounts() throws Exception {
        var html = page(browser(), "/spots");
        assertThat(html).contains("첫 화면 위", "70,000원", "728×90px").doesNotContain("노출", "클릭");
        member("spw-look", "구경하는회원");
        assertThat(page(signedIn("spw-look"), "/spots/apply?spot=" + top + "&spot=" + side)).contains("첫 화면 위", "입금자 이름")
                .doesNotContain("노출", "클릭");
        assertThat(get(browser(), "/spots/my").statusCode()).isEqualTo(302);
    }

    @Test
    void severalAdsArePaidAtOnceAndGoUp() throws Exception {
        long member = member("spw-two", "두자리광고주");
        var client = applied("spw-two", 200000, Map.of("tax", true, "businessNo", "123-45-67890", "taxEmail", "tax@example.com"),
                Ad.of(top, day(3), 2, "새해 재고 정리"), Ad.of(side, day(5), 2, "중고 서버 매입"));
        long order = order(member);
        var ids = items(order);
        assertThat(page(client, "/spots/my")).contains("확인 중", "새해 재고 정리").doesNotContain(ACCOUNT);
        assertThat(location(get(client, "/spots/apply"))).as("one application at a time").isEqualTo("/spots/my");
        assertThat(adminPage()).contains("새해 재고 정리", "https://shop.example.com/sale", "승인", "거절")
                .doesNotContain("두자리광고주", "123-45-67890", "tax@example.com");

        assertThat(press("/items/" + ids.get(0) + "/approve")).isEqualTo(204);
        assertThat(status(order)).as("the other is still to be looked at").isEqualTo("REVIEW");
        assertThat(press("/items/" + ids.get(1) + "/approve")).isEqualTo(204);
        assertThat(press("/items/" + ids.get(1) + "/approve")).isEqualTo(409);
        assertThat(lastMessage(member)).contains("200,000원", ACCOUNT);
        assertThat(page(client, "/spots/my")).contains("입금 기다림", "200,000원", ACCOUNT);

        assertThat(hook(deposited("spw-1", "spw-two", 200000)).statusCode()).isBetween(200, 204);
        assertThat(status(order)).isEqualTo("PAID");
        assertThat(banner(ids.get(0))).isNotNull();
        assertThat(banner(ids.get(1))).isNotNull();
        assertThat(page(client, "/spots/my")).contains("시작 전", "그림 바꾸기");
        assertThat(page(browser(), "/")).as("not before its first day").doesNotContain("alt=\"새해 재고 정리\"");

        jdbcTemplate.update("UPDATE banners SET starts_at = created_at WHERE id = ?", banner(ids.get(0)));
        evict();
        assertThat(page(browser(), "/")).contains("alt=\"새해 재고 정리\"", "slot-mark");

        assertThat(adminPage()).contains("발행하기");
        assertThat(sendJson("POST", API + "/orders/" + order + "/tax/view", admin(), PASSWORD, "{}").body())
                .contains("123-45-67890", "tax@example.com", "200000");
        assertThat(press("/orders/" + order + "/tax")).isEqualTo(204);
        assertThat(press("/orders/" + order + "/tax")).isEqualTo(409);
    }

    /** 배너 그룹을 저장하면 첫 화면이 배너를 다시 읽습니다. */
    private void evict() throws Exception {
        assertThat(press("/places/" + top, place(group, "첫 화면 위", 70000, 2, true))).isEqualTo(204);
        sendJson("PUT", "/api/admin/banner-groups/" + group, admin(), PASSWORD, """
                {"code":"spw_top","name":"그룹 spw_top","slots":["HOME_TOP"],"active":true}""");
    }

    @Test
    void onlyTheApprovedOnesArePaid() throws Exception {
        long member = member("spw-part", "일부만승인");
        var client = applied("spw-part", 100000, Map.of(), Ad.of(top, day(20), 1, "좋은 광고"), Ad.of(side, day(20), 1, "안 되는 광고"));
        long order = order(member);
        var ids = items(order);
        assertThat(press("/items/" + ids.get(1) + "/refuse", "{\"reason\":\" \"}")).isEqualTo(400);
        assertThat(press("/items/" + ids.get(1) + "/refuse", "{\"reason\":\"글자가 잘렸습니다.\"}")).isEqualTo(204);
        assertThat(press("/items/" + ids.get(0) + "/approve")).isEqualTo(204);
        assertThat(lastMessage(member)).contains("글자가 잘렸습니다.", "70,000원").doesNotContain("100,000원");
        assertThat(page(client, "/spots/my")).contains("승인 안 됨: 글자가 잘렸습니다.", "70,000원");
        assertThat(press("/orders/" + order + "/confirm")).isEqualTo(204);
        assertThat(press("/orders/" + order + "/confirm")).isEqualTo(409);
        assertThat(banner(ids.get(0))).isNotNull();
        assertThat(banner(ids.get(1))).isNull();
    }

    @Test
    void aTokenOrderOfTheSameNameAndAmountLeavesTheDepositToTheAdministrator() throws Exception {
        long member = member("spw-same", "겹치는입금");
        applied("spw-same", 30000, Map.of(), Ad.of(side, day(40), 1, "겹친 광고"));
        long order = order(member);
        assertThat(press("/items/" + items(order).getFirst() + "/approve")).isEqualTo(204);
        long seller = seller("spw-seller", "토큰사는회원");
        jdbcTemplate.update("INSERT INTO twocpu_token_orders (user_id, tokens, amount, depositor, status, created_at, expires_at)"
                + " SELECT ?, 30, 30000, 'spw-same', 'WAITING', created_at, expires_at FROM twocpu_spot_orders WHERE id = ?", seller, order);
        hook(deposited("spw-2", "spw-same", 30000));
        assertThat(status(order)).isEqualTo("WAITING");
        assertThat(press("/orders/" + order + "/confirm")).isEqualTo(204);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM twocpu_token_deposits WHERE depositor = 'spw-same' AND status = 'WAITING'",
                Integer.class)).as("the deposit is used").isZero();
    }

    @Test
    void thePictureIsLookedAtAgainAndAStoppedAdTellsTheRefund() throws Exception {
        long member = member("spw-change", "그림바꾸는회원");
        var client = applied("spw-change", 140000, Map.of(), Ad.of(top, day(50), 2, "처음 그림"));
        long order = order(member);
        long item = items(order).getFirst();
        press("/items/" + item + "/approve");
        assertThat(press("/orders/" + order + "/confirm")).isEqualTo(204);

        var other = send(client, "/spots/my/" + item + "/picture", new Multipart().field("imageAlt", "바꾼 그림")
                .field("linkUrl", "https://shop.example.com/new").file("file", TestPictures.png(1456, 180)));
        assertThat(other.statusCode()).as(other.body()).isEqualTo(204);
        assertThat(page(client, "/spots/my")).contains("바꿀 그림을 확인하고 있습니다.");
        assertThat(adminPage()).contains("그림 바꾸기", "바꾼 그림");
        assertThat(press("/items/" + item + "/picture/approve")).isEqualTo(204);
        assertThat(jdbcTemplate.queryForObject("SELECT image_alt FROM banners WHERE id = ?", String.class, banner(item))).isEqualTo("바꾼 그림");

        member("spw-stranger", "남의광고회원");
        assertThat(send(signedIn("spw-stranger"), "/spots/my/" + item + "/picture", new Multipart().field("imageAlt", "남")
                .field("linkUrl", "https://x.example")).statusCode()).isEqualTo(404);

        startedAgo(item, 6); // 이레째: 남은 날은 이레
        assertThat(press("/items/" + item + "/stop")).isEqualTo(204);
        assertThat(press("/items/" + item + "/stop")).isEqualTo(409);
        assertThat(lastMessage(member)).contains("70,000원");
        assertThat(page(client, "/spots/my")).contains("내림", "70,000원을 돌려드립니다.");
        assertThat(adminPage()).contains("내림, 70,000원 환불");

        // 이미 내보낸 그림 그대로 다시: 확인 없이 바로 입금을 기다립니다. 내린 것은 아니므로 다시 봅니다.
        var again = apply(client, "spw-change", 70000, Map.of(), new Ad(top, day(51), 1, "바꾼 그림", null, item));
        assertThat(again.statusCode()).as(again.body()).isEqualTo(204);
        assertThat(status(order(member))).as("a stopped ad is looked at again").isEqualTo("REVIEW");
        assertThat(location(submitForm(client, "/spots/my", "/spots/my/cancel", Map.of()))).isEqualTo("/spots/my");
        assertThat(status(order(member))).isEqualTo("CANCELED");
    }

    @Test
    void theSameAdGoesOnWithoutBeingLookedAtAgain() throws Exception {
        long member = member("spw-again", "이어가는회원");
        var client = applied("spw-again", 30000, Map.of(), Ad.of(side, day(60), 1, "이어 갈 광고"));
        long order = order(member);
        long item = items(order).getFirst();
        press("/items/" + item + "/approve");
        press("/orders/" + order + "/confirm");
        jdbcTemplate.update("UPDATE twocpu_spot_items SET link_url = 'https://shop.example.com/sale' WHERE id = ?", item);
        var answer = apply(client, "spw-again", 30000, Map.of(), new Ad(side, day(1), 1, "이어 갈 광고", null, item));
        assertThat(answer.statusCode()).as(answer.body()).isEqualTo(204);
        assertThat(status(order(member))).isEqualTo("WAITING");
    }

    @Test
    void wrongApplicationsAreToldAtTheirField() throws Exception {
        member("spw-wrong", "잘못적은회원");
        var client = signedIn("spw-wrong");
        var small = apply(client, "이름", 70000, Map.of(), new Ad(top, day(10), 1, "작은 그림", TestPictures.png(300, 90), null));
        assertThat(small.statusCode()).isEqualTo(400);
        assertThat(small.body()).contains("items[0].file", "728×90px");
        assertThat(apply(client, "이름", 70000, Map.of(), Ad.of(top, day(2), 1, "너무 빠름")).body()).contains("items[0].startsOn");
        assertThat(apply(client, "이름", 210000, Map.of(), Ad.of(top, day(10), 3, "세 주")).body()).contains("items[0].weeks");
        assertThat(apply(client, "이름", 1000, Map.of(), Ad.of(top, day(10), 1, "싼 값")).statusCode()).isEqualTo(409);
        assertThat(apply(client, "이름", 70000, Map.of("tax", true), Ad.of(top, day(10), 1, "사업자 번호 없음")).body()).contains("businessNo");
        assertThat(apply(client, "이름", 210000, Map.of(), Ad.of(top, day(70), 1, "하나"), Ad.of(top, day(70), 1, "둘"), Ad.of(top, day(70), 1, "셋"))
                .body()).as("only two seats").contains("items[2].startsOn");
    }

    @Test
    void nothingIsSoldWithoutAnAccount() throws Exception {
        member("spw-none", "계좌없는날");
        var client = signedIn("spw-none");
        siteSettings().put(SpotSettings.ACCOUNT_KEY, "");
        try {
            assertThat(page(client, "/spots")).doesNotContain("70,000원");
            assertThat(apply(client, "이름", 70000, Map.of(), Ad.of(top, day(80), 1, "못 삼")).statusCode()).isEqualTo(409);
            assertThat(adminPage()).contains("입금 계좌 없음");
        } finally {
            siteSettings().put(SpotSettings.ACCOUNT_KEY, ACCOUNT);
        }
    }
}
