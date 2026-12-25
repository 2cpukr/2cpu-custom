package com.javaboard.sites.twocpu;

import com.javaboard.domain.board.Board;
import com.javaboard.domain.board.BoardGroup;
import com.javaboard.domain.board.BoardSettings;
import com.javaboard.domain.board.DeletedCommentDisplay;
import com.javaboard.domain.security.AclPermission;
import com.javaboard.domain.security.AclPolicy;
import com.javaboard.domain.security.AclSubjectType;
import com.javaboard.repository.board.BoardGroupRepository;
import com.javaboard.repository.board.BoardRepository;
import com.javaboard.support.BrowserTest;
import com.javaboard.support.BrowserTestSupport;
import com.microsoft.playwright.Browser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 코어와 합친 2cpu 화면을 실제 브라우저(헤드리스 Chromium)로 엽니다: 첫 화면·로그인·회원가입·관리자 로그인을 PC와
 * 휴대폰 폭으로 열어 로고와 바닥글이 보이고 옆으로 밀리지 않는지 봅니다. 브라우저 콘솔의 스크립트 오류와 CSP 위반은
 * 테스트마다 실패입니다(javaboard {@code BrowserTestSupport}). {@code JAVABOARD_BROWSER_TESTS=true}일 때만 돕니다.
 * 화면 사진은 build/browser-screenshots. 아이디는 "browser-side-", 게시판 코드는 "side_"로 시작.
 */
@BrowserTest
class TwoCpuScreensBrowserTest extends BrowserTestSupport {

    private static final String PHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 "
            + "(KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1";
    private static final String MEMBER = "browser-side-member";
    private static final String PASSWORD = "Br0wser!side";

    @Autowired
    private BoardGroupRepository boardGroups;

    @Autowired
    private BoardRepository boards;

    @BeforeAll
    void seed() {
        members().member(MEMBER, PASSWORD, "사이드회원");
        var board = boards.save(new Board(boardGroups.save(new BoardGroup("side_group", "사이드 그룹", 0, true)), "side_board",
                new BoardSettings("사이드 게시판", null, 15, DeletedCommentDisplay.SHOW_TEXT, 0, true)));
        aclPolicyRepository.save(AclPolicy.allow("BOARD", String.valueOf(board.getId()), AclPermission.LIST, AclSubjectType.LEVEL, "1"));
    }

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

    /**
     * 사이드바에서는 닉네임과 메뉴가 먼저 읽힙니다: 닉네임은 메뉴 글자와 같은 크기이고, 레벨과 메뉴의 묶음 제목은 본문의
     * 상자 제목(코어 .box-title)과 같은 흐린 회색입니다.
     */
    @ParameterizedTest
    @ValueSource(ints = {1280, 390})
    void theLevelAndTheMenuTitlesStayInTheBackground(int width) {
        openPage(new Browser.NewContextOptions().setViewportSize(width, 800));
        signInAs(MEMBER, PASSWORD);
        page.navigate("/my");
        openPhoneMenu();
        var nickname = page.locator("#profile-card .profile-nickname");
        var menuTitle = page.locator("#board-menu p").first();
        assertThat(nickname).hasText("사이드회원");
        assertThat(menuTitle).isVisible();
        screenshot("2cpu-sidebar-" + width);
        assertThat(style(nickname, "fontSize")).isEqualTo(style(page.locator("#board-menu a").first(), "fontSize"));
        var boxTitle = page.locator("#content .box-title").first();
        assertThat(style(page.locator("#profile-card .level-mark"), "color")).isEqualTo(style(boxTitle, "color"));
        for (var look : List.of("color", "fontSize", "fontWeight")) {
            assertThat(style(menuTitle, look)).as("menu title " + look).isEqualTo(style(boxTitle, look));
        }
    }

    private static String name(String path) {
        return path.equals("/") ? "-home" : path.replace('/', '-');
    }
}
