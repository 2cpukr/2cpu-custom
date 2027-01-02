package com.javaboard.sites.twocpu.spot;

import com.javaboard.domain.common.ImageType;
import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.service.admin.dashboard.AdminTodo;
import com.javaboard.service.banner.BannerImageStore;
import com.javaboard.service.banner.PlacedBanners;
import com.javaboard.sites.twocpu.token.BankAlerts;
import com.javaboard.support.TestPictures;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;

import java.net.http.HttpClient;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.javaboard.support.TextOrder.inOrder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 배너 판매와 배너 관리가 서로를 아는지, 그리고 판 뒤의 일: 안 나오는 광고, 환불과 세금계산서, 알림. 아이디는 "spf-"로 시작합니다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpotFollowTest extends SpotTestBase {

    private static final String IN_GROUP = "id IN (SELECT banner_id FROM banner_group_banners WHERE banner_group_id = ?)";

    @Autowired
    private SpotReminders reminders;
    @Autowired
    private PlacedBanners placed;
    @Autowired
    private BannerImageStore images;
    @Autowired
    private SpotOrderRepository orders;
    @Autowired
    private SpotItemRepository items;
    @Autowired
    private SpotHidden hidden;

    private long group;
    private long spot;

    @Override
    String admin() {
        return "spf-admin";
    }

    @BeforeAll
    void seed() throws Exception {
        siteSettings().put(SpotSettings.ACCOUNT_KEY, "국민은행 000000-00-000000 배너");
        menuAdmin(admin(), PASSWORD);
        group = group("spf_list", "BOARD_TOP");
        spot = spot(group, "목록 위", 70000, 2);
    }

    /** 테스트마다 빈 자리에서 시작합니다. */
    @AfterEach
    void clear() throws Exception {
        jdbcTemplate.update("DELETE FROM twocpu_spot_items");
        jdbcTemplate.update("DELETE FROM twocpu_spot_orders");
        jdbcTemplate.update("UPDATE banners SET is_active = FALSE WHERE " + IN_GROUP, group);
        slot("on", true);
        slot("turns", true);
    }

    private void slot(String what, boolean value) throws Exception {
        assertThat(sendJson("PUT", "/api/admin/banner-slots/BOARD_TOP/" + what, admin(), PASSWORD, "{\"" + what + "\":" + value + "}").statusCode()).isEqualTo(204);
    }

    private String admin(String path) throws Exception {
        return send(request(path, admin(), PASSWORD).header("Accept", "text/html")).body();
    }

    /** 광고 하나를 사서 돈까지 냅니다. 시작한 지 {@code ago}일 됐습니다(0보다 작으면 아직). */
    private long bought(HttpClient client, long member, String name, int weeks, int ago, Map<String, ?> more) throws Exception {
        var answer = apply(client, name, 70000 * weeks, more, Ad.of(spot, seats.today().plusDays(20), weeks, name + " 광고"));
        assertThat(answer.statusCode()).as(answer.body()).isEqualTo(204);
        long order = order(member);
        long item = items(order).getFirst();
        assertThat(press("/items/" + item + "/approve")).isEqualTo(204);
        assertThat(press("/orders/" + order + "/confirm")).isEqualTo(204);
        if (ago >= 0) {
            startedAgo(item, ago);
            jdbcTemplate.update("UPDATE banners SET starts_at = NULL WHERE id = ?", banner(item));
        }
        return item;
    }

    /** 관리자가 직접 올린 배너. */
    private void own(String name) {
        var file = images.storeWithSmaller(TestPictures.png(728, 90), ImageType.PNG);
        transaction.executeWithoutResult(status -> placed.place(group, name, new PlacedBanners.Picture(file, name, "https://own.example"), null, null));
    }

    private void turn(long group, boolean on) throws Exception {
        assertThat(sendJson("PUT", "/api/admin/banner-groups/" + group + "/on", admin(), PASSWORD, "{\"on\":" + on + "}").statusCode()).isEqualTo(204);
    }

    /** 배너 그룹을 복사하면 팔린 광고도 함께 쓰고, 바꿔 켜면 상품이 새 그룹으로 옮겨 계속 나옵니다. 되돌리면 상품도 돌아옵니다. */
    @Test
    void soldAdsFollowTheGroupThatTakesOver() throws Exception {
        long member = member("spf-move", "옮김회원");
        long item = bought(signedIn("spf-move"), member, "옮김", 2, 1, Map.of());
        var made = sendJson("POST", "/api/admin/banner-groups", admin(), PASSWORD, """
                {"name":"새 그룹","slots":["BOARD_TOP"],"active":false,"copyOf":%d}""".formatted(group));
        assertThat(made.statusCode()).as(made.body()).isEqualTo(201);
        long copy = JsonPath.parse(made.body()).read("$.id", Long.class);
        long later = bought(signedIn("spf-move"), member, "복사 뒤", 1, -1, Map.of());
        assertThat(groupsOf(item)).containsExactly(group, copy);
        assertThat(groupsOf(later)).as("복사한 뒤에 팔림").containsExactly(group);
        turn(group, false);
        assertThat(hidden.of(items.findAllById(List.of(item)))).as("아직 이어받은 그룹이 없음").containsValue("그룹 꺼짐");
        assertThat(admin("/admin/banner-groups")).contains(">멈춤<", "그룹을 켜면 다시 팝니다.");
        turn(copy, true);
        assertThat(sellingGroup()).isEqualTo(copy);
        assertThat(groupsOf(later)).containsExactly(group, copy);
        assertThat(hidden.of(items.findAllById(List.of(item)))).isEmpty();
        assertThat(admin("/admin/twocpu-spots")).contains("/admin/banner-groups#group-" + copy);
        turn(copy, false);
        turn(group, true);
        assertThat(sellingGroup()).isEqualTo(group);
        assertThat(hidden.of(items.findAllById(List.of(item)))).isEmpty();
    }

    /** 끝나는 날이 있는 그룹의 광고는 그날까지만 팔고, 바로 이어받을 복사한 그룹이 있으면 그 끝까지 팝니다. */
    @Test
    void adsAreSoldOnlyUntilTheGroupEnds() throws Exception {
        long until = group("spf_until", "COMMENTS_BOTTOM");
        long sold = spot(until, "끝나는 자리", 10000, 2);
        member("spf-until", "끝나는날회원");
        var client = signedIn("spf-until");
        var first = seats.today().plusDays(SpotSeats.FIRST);
        end(until, first.plusDays(7));
        assertThat(apply(client, "끝", 20000, Map.of(), Ad.of(sold, first, 2, "두 주")).body()).contains("이 자리는 " + first.plusDays(6) + "까지만 팝니다.");
        assertThat(apply(client, "끝", 10000, Map.of(), Ad.of(sold, first.plusDays(1), 1, "하루 넘김")).statusCode()).isEqualTo(409);
        assertThat(page(client, "/spots/apply?spot=" + sold)).contains(first.plusDays(7).toString()).doesNotContain(first.plusDays(6) + ",");

        var made = sendJson("POST", "/api/admin/banner-groups", admin(), PASSWORD, """
                {"name":"이어받을 그룹","slots":["COMMENTS_BOTTOM"],"active":true,"copyOf":%d,"startsAt":"%sT00:00"}""".formatted(until, first.plusDays(7)));
        assertThat(made.statusCode()).as(made.body()).isEqualTo(201);
        assertThat(apply(client, "끝", 20000, Map.of(), Ad.of(sold, first, 2, "두 주")).statusCode()).as("이어받을 그룹까지").isEqualTo(204);

        turn(JsonPath.parse(made.body()).read("$.id", Long.class), false);
        end(until, first.plusDays(6));
        assertThat(admin("/admin/banner-groups")).satisfies(inOrder(">멈춤<", "1주 광고를 다 내기 전에 그룹이 끝납니다.", "#group-" + until, "기간 바꾸러 가기"));
        assertThat(page(client, "/spots")).doesNotContain("끝나는 자리");
    }

    /** 그룹이 {@code to}일 0시에 끝나게 합니다. */
    private void end(long group, LocalDate to) throws Exception {
        assertThat(sendJson("PUT", "/api/admin/banner-groups/" + group, admin(), PASSWORD, """
                {"name":"끝나는 그룹","slots":["COMMENTS_BOTTOM"],"active":true,"endsAt":"%sT00:00"}""".formatted(to)).statusCode()).isEqualTo(200);
    }

    /** 입금 계좌가 없으면 배너 그룹 목록에서 바로 적으러 갑니다. */
    @Test
    void theGroupListSaysThatThereIsNoAccount() throws Exception {
        siteSettings().put(SpotSettings.ACCOUNT_KEY, "");
        try {
            assertThat(admin("/admin/banner-groups")).satisfies(inOrder(">멈춤<", "입금 받을 계좌가 없습니다.",
                    "/admin/settings#setting-" + SpotSettings.ACCOUNT_KEY + "\"", "계좌 적으러 가기"));
        } finally {
            siteSettings().put(SpotSettings.ACCOUNT_KEY, "국민은행 000000-00-000000 배너");
        }
        assertThat(admin("/admin/banner-groups")).contains("파는 중, 1주").doesNotContain("계좌 적으러 가기");
    }

    /** 광고의 배너가 들어 있는 그룹들. */
    private List<Long> groupsOf(long item) {
        return jdbcTemplate.queryForList("SELECT banner_group_id FROM banner_group_banners WHERE banner_id = ? ORDER BY banner_group_id", Long.class, banner(item));
    }

    /** 상품이 지금 파는 그룹. */
    private long sellingGroup() {
        return jdbcTemplate.queryForObject("SELECT group_id FROM twocpu_spots WHERE id = ?", Long.class, spot);
    }

    /** 광고 상품 표에서 이 상품의 줄(다른 테스트의 상품도 함께 있음). */
    private String product() throws Exception {
        var page = admin("/admin/twocpu-spots");
        int from = page.indexOf(">목록 위<", page.indexOf("id=\"places-title\""));
        return page.substring(from, page.indexOf("</tr>", from));
    }

    /** 대시보드의 할 일 줄. */
    private String todos() throws Exception {
        var page = admin("/admin/dashboard");
        int from = page.indexOf("id=\"todos\"");
        return from < 0 ? "" : page.substring(from, page.indexOf("</section>", from));
    }

    private int messages(long member) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM messages WHERE receiver_id = ?", Integer.class, member);
    }

    @Test
    void anAdThatIsNotSeenIsToldToAll() throws Exception {
        long member = member("spf-hidden", "안나오는광고");
        var client = signedIn("spf-hidden");
        long item = bought(client, member, "안나옴", 1, 1, Map.of());
        assertThat(page(client, "/spots/my")).contains("게시 중").doesNotContain("잠시 안 나옴");
        assertThat(admin("/admin/twocpu-spots")).contains("파는 중").doesNotContain("안 나옴");
        assertThat(admin("/admin/banner-slots")).contains("파는 중, 1주 70,000원", "돈 받은 광고 1개가 이 위치에 나오고 있습니다");

        // 팔린 배너는 배너 관리에서 바꾸지 않습니다.
        assertThat(admin("/admin/banners")).contains("팔린 광고", "배너 판매에서 보기");
        assertThat(sendJson("PUT", "/api/admin/banners/" + banner(item) + "/on", admin(), PASSWORD, "{\"on\":false}").statusCode()).isEqualTo(409);

        slot("on", false);
        assertThat(page(client, "/spots/my")).contains("잠시 안 나옴", "사이트 사정으로 잠시 나오지 않고 있습니다.");
        assertThat(admin("/admin/twocpu-spots")).satisfies(inOrder(">안 나옴<", "위치 꺼짐", "/admin/banner-slots\" target=\"_blank\"", "고치러 가기", "못 팖", "위치 꺼짐"));
        assertThat(todos()).contains("안 나오는 배너 광고");
        assertThat(admin("/admin/banner-groups")).satisfies(inOrder("광고 판매", ">멈춤<", "배너 위치가 꺼져 있습니다.", "/admin/banner-slots\"", "위치 켜러 가기"));
        assertThat(page(client, "/spots")).as("not sold where nobody would see it").doesNotContain("목록 위");
        reminders.run();
        assertThat(lastMessage(member)).as("not told that it is up").doesNotContain("시작");
    }

    @Test
    void ownBannersTakeSeatsToo() throws Exception {
        long member = member("spf-own", "자리세는회원");
        var client = signedIn("spf-own");
        own("직접 1");
        assertThat(product()).contains("직접 올린 것 1개").doesNotContain("다 참");
        own("직접 2");
        assertThat(product()).satisfies(inOrder("직접 올린 것 2개", "다 참", "직접 올린 배너를 끄면 더 팔 수 있음"));
        assertThat(page(client, "/spots")).contains("다 팔림");
        assertThat(apply(client, "이름", 70000, Map.of(), Ad.of(spot, seats.today().plusDays(10), 1, "못 삼")).body()).contains("다 팔렸습니다");

        // 비율이 작은 둘은 한 자리입니다.
        jdbcTemplate.update("UPDATE banners SET show_share = 25 WHERE " + IN_GROUP, group);
        long item = bought(client, member, "자리", 1, -1, Map.of());
        // 산 뒤에 관리자가 배너를 올려도 산 날 그대로 나옵니다.
        assertThat(jdbcTemplate.queryForObject("SELECT starts_on FROM twocpu_spot_items WHERE id = ?", LocalDate.class, item))
                .isEqualTo(seats.today().plusDays(20));
    }

    @Test
    void aPlaceKeptToItsFirstBannerIsSoldToOneOnly() throws Exception {
        slot("turns", false);
        assertThat(product()).contains("못 팖", SpotPlaces.ONE_ONLY);
        assertThat(admin("/admin/banner-groups")).satisfies(inOrder(">멈춤<", "1개만 팔 수 있는 위치입니다.", "/admin/twocpu-spots\"", "팔 개수 바꾸러 가기"));
        assertThat(press("/places/" + spot, place(group, "목록 위", 70000, 1, true))).isEqualTo(204);
        try {
            assertThat(product()).contains("파는 중").doesNotContain("못 팖");
            own("맨 앞");
            assertThat(product()).contains("못 팖", "앞 배너에 가려짐");
        } finally {
            assertThat(press("/places/" + spot, place(group, "목록 위", 70000, 2, true))).isEqualTo(204);
        }
    }

    @Test
    void aGroupIsSoldOnceAndKeptWhileAdsRun() throws Exception {
        long member = member("spf-group", "그룹지키는회원");
        assertThat(sendJson("POST", API + "/places", admin(), PASSWORD, place(group, "또 하나", 1000, 4, true)).body()).contains("groupId", "목록 위");
        long other = group("spf_other", "ARTICLE_TOP");
        bought(signedIn("spf-group"), member, "그룹", 1, -1, Map.of());
        assertThat(sendJson("POST", API + "/places/" + spot, admin(), PASSWORD, place(other, "목록 위", 70000, 2, true)).body()).contains("groupId", "팔린 광고");
        assertThat(press("/places/" + spot, place(group, "목록 위", 70000, 2, true))).as("its price and the like").isEqualTo(204);
    }

    @Test
    void moneyGivenBackIsMarkedAndLeavesTheTaxInvoice() throws Exception {
        long member = member("spf-money", "환불받는회원");
        var client = signedIn("spf-money");
        var tax = Map.of("tax", true, "businessNo", "123-45-67890", "taxEmail", "tax@example.com");
        long all = bought(client, member, "모두환불", 1, -1, tax);
        assertThat(press("/items/" + all + "/refund")).as("nothing to give back yet").isEqualTo(409);
        assertThat(press("/items/" + all + "/stop")).isEqualTo(204);
        assertThat(admin("/admin/twocpu-spots")).contains("70,000원 돌려줄 것", "없음").doesNotContain("발행하기<");
        assertThat(press("/orders/" + order(member) + "/tax")).as("nothing was kept").isEqualTo(409);
        assertThat(todos()).contains("배너 광고 환불");
        assertThat(press("/items/" + all + "/refund")).isEqualTo(204);
        assertThat(press("/items/" + all + "/refund")).isEqualTo(409);
        assertThat(admin("/admin/twocpu-spots")).contains("70,000원 돌려줌").doesNotContain("돌려줄 것");
        assertThat(todos()).doesNotContain("배너 광고 환불");
        assertThat(page(client, "/spots/my")).contains("70,000원을 돌려드렸습니다.");

        long part = bought(client, member, "반만환불", 2, 6, tax);
        long order = order(member);
        assertThat(press("/orders/" + order + "/tax")).isEqualTo(204);
        assertThat(admin("/admin/twocpu-spots")).contains("발행함");
        assertThat(press("/items/" + part + "/stop")).isEqualTo(204);
        assertThat(admin("/admin/twocpu-spots")).contains("고쳐 발행할 것", "발행하기<");
        assertThat(sendJson("POST", API + "/orders/" + order + "/tax/view", admin(), PASSWORD, "{}").body()).contains("\"amount\":70000");
        assertThat(press("/orders/" + order + "/tax")).isEqualTo(204);
        assertThat(press("/orders/" + order + "/tax")).isEqualTo(409);
    }

    @Test
    void theBuyerIsToldOfTheStartAndTheEndOnce() throws Exception {
        long member = member("spf-told", "쪽지받는회원");
        var client = signedIn("spf-told");
        long item = bought(client, member, "알림", 1, -1, Map.of());
        int before = messages(member);
        reminders.run();
        assertThat(messages(member)).as("not before it starts").isEqualTo(before);

        startedAgo(item, 0);
        jdbcTemplate.update("UPDATE banners SET starts_at = NULL WHERE id = ?", banner(item));
        reminders.run();
        reminders.run();
        assertThat(lastMessage(member)).contains("광고가 시작됐습니다", "목록 위");
        assertThat(messages(member)).isEqualTo(before + 1);

        startedAgo(item, 3); // 이레짜리: 사흘 남음
        reminders.run();
        reminders.run();
        assertThat(lastMessage(member)).contains("광고가 곧 끝납니다", "1주 더");
        assertThat(messages(member)).isEqualTo(before + 2);

        // 이미 이어서 샀으면 알리지 않습니다.
        jdbcTemplate.update("UPDATE twocpu_spot_items SET end_told_at = NULL WHERE id = ?", item);
        var again = apply(client, "알림", 70000, Map.of(), new Ad(spot, seats.today().plusDays(4), 1, "알림 광고", null, item));
        assertThat(again.statusCode()).as(again.body()).isEqualTo(204);
        reminders.run();
        assertThat(messages(member)).isEqualTo(before + 2);
    }

    @Test
    void aDepositToLookForIsAThingToDo() throws Exception {
        long member = member("spf-todo", "입금할회원");
        assertThat(apply(signedIn("spf-todo"), "입금", 70000, Map.of(), Ad.of(spot, seats.today().plusDays(20), 1, "입금 광고")).statusCode()).isEqualTo(204);
        assertThat(todos()).contains("배너 광고 확인").doesNotContain("배너 광고 입금 확인");
        assertThat(press("/items/" + items(order(member)).getFirst() + "/approve")).isEqualTo(204);
        assertThat(todos()).as("deposits are found by their alerts").doesNotContain("배너 광고");

        // 입금 알림을 쓰지 않으면 관리자가 통장을 봅니다.
        var menus = mock(AdminMenuAccess.class);
        when(menus.canRead(SpotAdminView.MENU)).thenReturn(true);
        assertThat(new SpotTodos(orders, items, hidden, mock(BankAlerts.class), menus).waiting())
                .contains(new AdminTodo("배너 광고 입금 확인", 1, SpotAdminView.PATH));
    }
}
