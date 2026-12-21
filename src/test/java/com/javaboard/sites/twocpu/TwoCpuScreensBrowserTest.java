package com.javaboard.sites.twocpu;

import com.javaboard.support.BrowserTest;
import com.javaboard.support.BrowserTestSupport;
import com.microsoft.playwright.Browser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * 코어와 합친 2cpu 화면을 실제 브라우저(헤드리스 Chromium)로 엽니다: 첫 화면·로그인·회원가입·관리자 로그인을 PC와
 * 휴대폰 폭으로 열어 로고와 바닥글이 보이고 옆으로 밀리지 않는지 봅니다. 브라우저 콘솔의 스크립트 오류와 CSP 위반은
 * 테스트마다 실패입니다(javaboard {@code BrowserTestSupport}). {@code JAVABOARD_BROWSER_TESTS=true}일 때만 돕니다.
 * 화면 사진은 build/browser-screenshots.
 */
@BrowserTest
class TwoCpuScreensBrowserTest extends BrowserTestSupport {

    private static final String PHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 "
            + "(KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1";

    @ParameterizedTest
    @ValueSource(strings = {"/", "/login", "/register"})
    void sitePagesShowTheLogoAndFitADesktopAndAPhone(String path) {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate(path);
        screenshot("2cpu-desktop" + name(path));
        assertThat(page.locator("#site-header img.twocpu-logo")).isVisible();
        assertThat(page.locator("#site-footer")).isVisible();
        expectNoSidewaysScroll("desktop " + path);
        context.close();

        openPage(new Browser.NewContextOptions().setViewportSize(390, 800).setUserAgent(PHONE));
        page.navigate(path);
        openPhoneMenu();
        screenshot("2cpu-phone" + name(path));
        assertThat(page.locator("#site-header img.twocpu-logo")).isVisible();
        expectNoSidewaysScroll("phone " + path);
    }

    @ParameterizedTest
    @ValueSource(ints = {1280, 390})
    void theAdminSignInPageOpensWithoutConsoleErrors(int width) {
        openPage(new Browser.NewContextOptions().setViewportSize(width, 800));
        page.navigate(ADMIN_LOGIN);
        screenshot("2cpu-admin-login-" + width);
        assertThat(page.locator("#username")).isVisible();
        expectNoSidewaysScroll("admin sign-in " + width);
    }

    private static String name(String path) {
        return path.equals("/") ? "-home" : path.replace('/', '-');
    }
}
