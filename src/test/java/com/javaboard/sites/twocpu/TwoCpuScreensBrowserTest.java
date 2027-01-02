package com.javaboard.sites.twocpu;

import com.javaboard.domain.board.Article;
import com.javaboard.domain.board.Board;
import com.javaboard.domain.board.BoardGroup;
import com.javaboard.domain.board.BoardSettings;
import com.javaboard.domain.board.DeletedCommentDisplay;
import com.javaboard.domain.common.ImageType;
import com.javaboard.domain.logo.SiteLogo;
import com.javaboard.domain.security.AclPermission;
import com.javaboard.domain.security.AclPolicy;
import com.javaboard.domain.security.AclSubjectType;
import com.javaboard.repository.board.ArticleRepository;
import com.javaboard.repository.board.BoardGroupRepository;
import com.javaboard.repository.board.BoardRepository;
import com.javaboard.repository.logo.SiteLogoRepository;
import com.javaboard.service.logo.SiteLogosChangedEvent;
import com.javaboard.service.settings.siteicon.SiteIconStore;
import com.javaboard.support.BrowserTest;
import com.javaboard.support.BrowserTestSupport;
import com.javaboard.support.TestPictures;
import com.jayway.jsonpath.JsonPath;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitUntilState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;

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
    private static final String ADMIN = "browser-side-admin";
    private static final String PASSWORD = "Br0wser!side";

    @Autowired
    private BoardGroupRepository boardGroups;

    @Autowired
    private BoardRepository boards;

    @Autowired
    private ArticleRepository articles;

    @Autowired
    private SiteLogoRepository logos;

    @Autowired
    private SiteIconStore pictures;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private TransactionTemplate transactions;

    @BeforeAll
    void seed() {
        var member = members().member(MEMBER, PASSWORD, "사이드회원");
        var board = boards.save(new Board(boardGroups.save(new BoardGroup("side_group", "사이드 그룹", 0, true)), "side_board",
                new BoardSettings("사이드 게시판", null, 15, DeletedCommentDisplay.SHOW_TEXT, 0, true)));
        aclPolicyRepository.save(AclPolicy.allow("BOARD", String.valueOf(board.getId()), AclPermission.LIST, AclSubjectType.LEVEL, "1"));
        var post = articles.save(Article.post(board, member, "사이드바를 볼 글", "본문입니다.", false));
        post.startThread();
        articles.save(post);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/login", "/register"})
    void sitePagesShowTheLogoAndFitADesktopAndAPhone(String path) {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate(path);
        screenshot("2cpu-desktop" + name(path));
        assertThat(page.locator("#site-header img.twocpu-logo")).isVisible();
        assertThat(page.locator("#site-header img.twocpu-logo")).hasCSS("height", "56px");
        assertThat(page.locator("#site-footer")).isVisible();
        expectNoSidewaysScroll("desktop " + path);
        context.close();

        openPage(new Browser.NewContextOptions().setViewportSize(390, 800).setUserAgent(PHONE));
        page.navigate(path);
        screenshot("2cpu-phone" + name(path));
        assertThat(page.locator("#site-header img.twocpu-logo")).isVisible();
        assertThat(page.locator("#site-header img.twocpu-logo")).hasCSS("height", "32px");
        expectNoSidewaysScroll("phone " + path);
    }

    /** 관리자 > 로고 관리에서 휴대폰 그림을 따로 올리면 휴대폰에서만 그 그림이, 같은 높이로 나옵니다. */
    @Test
    void aPhoneShowsItsOwnLogoPicture() throws Exception {
        String pc = pictures.store(TestPictures.png(600, 112), ImageType.PNG);
        String phone = pictures.store(TestPictures.png(300, 120), ImageType.PNG);
        var logo = new SiteLogo();
        logo.show("휴대폰 그림 따로", pc, phone, null, null, true);
        changeLogos(() -> logos.save(logo));
        try {
            expectLogo(1280, pc, "56px");
            context.close();
            expectLogo(390, phone, "32px");
        } finally {
            changeLogos(() -> logos.deleteById(logo.getId()));
        }
    }

    private void expectLogo(int width, String picture, String height) {
        openPage(new Browser.NewContextOptions().setViewportSize(width, 800));
        page.navigate("/");
        var logo = page.locator("#site-header img.twocpu-logo");
        assertThat(logo).isVisible();
        assertThat(logo).hasCSS("height", height);
        assertThat((String) logo.evaluate("shown => shown.currentSrc")).endsWith(picture);
        expectNoSidewaysScroll("logo " + width);
        screenshot("2cpu-own-logo-" + width);
    }

    /** 관리자 화면처럼 바꾸고 알림(기억해 둔 로고를 다시 읽음). */
    private void changeLogos(Runnable change) {
        transactions.executeWithoutResult(status -> {
            change.run();
            events.publishEvent(new SiteLogosChangedEvent());
        });
    }

    /** 머리글 작은 배너는 큰 배너 바로 왼쪽, 큰 배너가 없으면 오른쪽 끝입니다(빈 자리도 그리는 관리자 미리보기 화면으로 봄). */
    @Test
    void theSmallHeaderBannerIsBesideTheLargeOne() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.setExtraHTTPHeaders(Map.of("X-Javaboard-Preview", "pc"));
        page.navigate("/");
        assertThat((String) page.locator(".twocpu-header-top").evaluate("""
                row => {
                    const [small, large] = ["small", "large"].map(size => row.querySelector(`.twocpu-header-${size}`));
                    const edge = box => Math.round(box.getBoundingClientRect().right);
                    const gap = Math.round(large.getBoundingClientRect().left) - edge(small);
                    const end = edge(large);
                    large.firstElementChild.remove();
                    return `${gap > 0 && gap <= 20} ${Math.abs(edge(small) - end) <= 1}`;
                }""")).isEqualTo("true true");
    }

    /** 머리글 배너의 그림이 아직 오지 않았어도 그림만큼 자리가 비어 있습니다: 그림이 온 뒤에 아래가 밀리지 않습니다. */
    @Test
    void theHeaderKeepsRoomForABannerStillOnItsWay() throws Exception {
        menuAdmin(ADMIN, PASSWORD);
        var image = uploadFile("/api/admin/banners/images", ADMIN, PASSWORD, "header.png", "image/png", TestPictures.png(936, 120));
        var group = sendJson("POST", "/api/admin/banner-groups", ADMIN, PASSWORD, """
                {"code":"side_header","name":"머리글","slots":["HEADER_LARGE"],"active":true}""");
        var banner = sendJson("POST", "/api/admin/banners", ADMIN, PASSWORD, """
                {"groupIds":[%d],"name":"머리글 배너","type":"IMAGE","imageFile":"%s","sortOrder":0,"active":true}""".formatted(
                JsonPath.parse(group.body()).read("$.id", Long.class), JsonPath.parse(image.body()).read("$.imageFile", String.class)));
        assertThat(banner.statusCode()).as(banner.body()).isEqualTo(201);
        try {
            openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
            page.route("**/site-images/**", held -> { }); // 그림을 끝까지 보내지 않음
            page.navigate("/", new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
            assertThat((String) page.locator("[data-slot=HEADER_LARGE] img").evaluate(
                    "picture => `${picture.naturalWidth} ${picture.clientWidth}x${picture.clientHeight}`")).isEqualTo("0 466x60");
        } finally {
            for (var table : List.of("banner_group_banners", "banners", "banner_group_slots", "banner_groups")) {
                jdbcTemplate.update("DELETE FROM " + table);
            }
        }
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
     * 사이드바에서 혼자 튀는 글자가 없습니다: 닉네임과 메뉴의 묶음 제목은 레벨처럼 작고(12px), 색·굵기는 닉네임은 넓은 화면 목록의 글쓴이 이름과 같게,
     * 묶음 제목은 본문의 상자 제목(남색 굵은 글자)과 달리 보통 굵기의 회색으로, 레벨은 옆의 아이콘(코어 .faint-icon)과 같은 흐린 톤으로 보입니다.
     * 먼저 있던 테마(flowbite-2cpu)에서는 본문의 상자 제목도 묶음 제목과 같은 흐린 글자입니다. 휴대폰에는 사이드바가 없습니다.
     */
    @Test
    void theSidebarLooksLikeTheTextBesideIt() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        signInAs(MEMBER, PASSWORD);
        page.navigate("/boards/side_board");
        page.evaluate("document.querySelector('.profile-toggle')?.click()"); // 접힌 로그인 상자를 폄
        var nickname = page.locator("#profile-card .profile-nickname");
        var menuTitle = page.locator("#board-menu p").first();
        assertThat(nickname).hasText("사이드회원");
        assertThat(menuTitle).isVisible();
        screenshot("2cpu-sidebar");
        var boxTitle = page.locator("#content .box-title").first();
        for (var small : List.of(nickname, menuTitle, page.locator("#profile-card .level-mark"))) {
            assertThat(style(small, "fontSize")).as("small text of the sidebar").isEqualTo("12px");
        }
        for (var look : List.of("color", "fontWeight")) {
            assertThat(style(nickname, look)).as("nickname " + look).isEqualTo(style(page.locator(".article-author").first(), look));
            assertThat(style(menuTitle, look)).as("menu title " + look).isNotEqualTo(style(boxTitle, look));
        }
        assertThat(style(menuTitle, "fontWeight")).isEqualTo(style(nickname, "fontWeight"));
        assertThat(style(page.locator("#profile-card .level-mark"), "color")).as("level")
                .isEqualTo(style(page.locator("#profile-card .faint-icon").first(), "color"));
        page.evaluate("document.documentElement.dataset.theme = 'flowbite-2cpu'");
        for (var look : List.of("color", "fontWeight")) {
            assertThat(style(menuTitle, look)).as("menu title of the earlier theme " + look).isEqualTo(style(boxTitle, look));
        }
    }

    /** 짧은 알림은 파일을 보내는 동안의 것까지 상자의 바탕에 남색 테두리와 진한 글자입니다. */
    @Test
    void aShortNoteHasTheColoursOfTheBoxes() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/login");
        page.evaluate("() => { window.javaboardProgressToast().show(0.4, '파일 올리는 중 40%'); }");
        var note = page.locator(".site-toast");
        assertThat(note).isVisible();
        screenshot("2cpu-toast");
        assertThat(note).hasCSS("background-color", "rgb(245, 247, 250)");
        assertThat(note).hasCSS("border-top-color", "rgb(34, 52, 95)");
        assertThat(note).hasCSS("color", "rgb(26, 35, 51)");
        assertThat(note.locator(".site-toast-bar")).hasCSS("background-color", "rgb(208, 216, 228)");
    }

    private static String name(String path) {
        return path.equals("/") ? "-home" : path.replace('/', '-');
    }
}
