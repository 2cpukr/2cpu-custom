package com.javaboard.sites.twocpu.spot;

import com.javaboard.support.BrowserTest;
import com.javaboard.support.BrowserTestSupport;
import com.javaboard.support.TestPictures;
import com.jayway.jsonpath.JsonPath;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.FilePayload;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/** 광고센터에서 두 자리를 골라 한 번에 신청하고, 관리자가 승인하고 입금을 확인하고 환불하기까지 화면의 버튼으로. 아이디는 "browser-spot-"으로 시작. */
@BrowserTest
class SpotBrowserTest extends BrowserTestSupport {

    private static final String MEMBER = "browser-spot-member";
    private static final String ADMIN = "browser-spot-admin";
    private static final String PASSWORD = "Br0wser!spot";

    @BeforeAll
    void seed() throws Exception {
        members().member(MEMBER, PASSWORD, "광고사는회원");
        menuAdmin(ADMIN, PASSWORD);
        siteSettings().put(SpotSettings.ACCOUNT_KEY, "국민은행 000000-00-000000 투씨피유");
        place("browser_spot_top", "HOME_TOP", "브라우저 위", 60000);
        place("browser_spot_board", "BOARD_TOP", "브라우저 목록", 80000);
    }

    @AfterAll
    void clear() {
        siteSettings().put(SpotSettings.ACCOUNT_KEY, "");
        jdbcTemplate.update("UPDATE banners SET is_active = FALSE");
        jdbcTemplate.update("DELETE FROM banner_group_slots");
    }

    private void place(String code, String slot, String name, int won) throws Exception {
        var group = sendJson("POST", "/api/admin/banner-groups", ADMIN, PASSWORD, """
                {"code":"%s","name":"%s","slots":["%s"],"active":true}""".formatted(code, code, slot));
        var added = sendJson("POST", SpotTestBase.API + "/places", ADMIN, PASSWORD,
                SpotTestBase.place(JsonPath.parse(group.body()).read("$.id", Long.class), name, won, 4, true));
        assertThat(added.statusCode()).as(added.body()).isEqualTo(HttpStatus.NO_CONTENT.value());
    }

    private static void fill(Locator ad, String said) {
        ad.locator("input[type=file]").setInputFiles(new FilePayload("ad.png", "image/png", TestPictures.png(728, 90)));
        ad.locator("[name$=linkUrl]").fill("shop.example.com");
        ad.locator("[name$=imageAlt]").fill(said);
    }

    @Test
    void twoPlacesArePickedFilledInAndPaidAtOnce() {
        openPage(new Browser.NewContextOptions().setViewportSize(390, 800));
        signInAs(MEMBER, PASSWORD);
        page.navigate("/spots");
        for (var name : new String[]{"브라우저 위", "브라우저 목록"}) {
            page.locator(".spot-offer").filter(new Locator.FilterOptions().setHasText(name)).locator("input").check();
        }
        assertThat(page.locator("main")).containsText("1주 140,000원");
        page.locator("main button[type=submit]").click();
        var ads = page.locator(".spot-one");
        assertThat(ads).hasCount(2);
        for (int i = 0; i < 2; i++) {
            if (!ads.nth(i).locator("[name$=linkUrl]").isVisible()) {
                ads.nth(i).locator("[data-open]").click();
            }
            fill(ads.nth(i), "브라우저 광고 " + i);
        }
        ads.nth(1).locator(".spot-weeks label").nth(1).click();
        assertThat(page.locator("#spot-total")).hasText("220,000원");
        page.locator("#depositor").fill("브라우저상사");
        page.locator("#spot-form button[type=submit]").click();
        page.waitForURL("**/spots/my");
        assertThat(page.locator("main")).containsText("확인 중");
        context.close();

        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate(ADMIN_LOGIN);
        page.locator("[name=username]").fill(ADMIN);
        page.locator("[name=password]").fill(PASSWORD);
        page.locator("[name=password]").press("Enter");
        page.waitForURL("**/admin**");
        page.navigate("/admin/twocpu-spots");
        page.locator("#open-place").click();
        assertThat(page.locator("#place-dialog")).isVisible();
        page.locator("#place-dialog [data-close]").first().click();
        for (int left = 1; left >= 0; left--) {
            page.locator(".approve-item").first().click();
            assertThat(page.locator("#reviews-title")).hasText("확인할 광고 " + left + "건");
        }
        page.locator(".confirm-order").click();
        assertThat(page.locator("#confirm-said")).hasText("브라우저상사 220,000원");
        page.locator("#confirm-submit").click();
        assertThat(page.locator(".stop-item")).hasCount(2);

        // 하나를 내리고, 돌려줄 돈을 보냈다고 적습니다.
        page.locator(".stop-item").first().click();
        assertThat(page.locator("#stop-refund")).hasText("60,000");
        page.locator("#stop-submit").click();
        assertThat(page.locator(".order-rows")).containsText("60,000원 돌려줄 것");
        page.locator(".refund-item").click();
        assertThat(page.locator("#refund-said")).hasText("브라우저상사 60,000원");
        page.locator("#refund-submit").click();
        assertThat(page.locator(".order-rows")).containsText("60,000원 돌려줌");
    }
}
