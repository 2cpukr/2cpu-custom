package com.javaboard.sites.twocpu;

import com.javaboard.domain.board.Article;
import com.javaboard.domain.board.Board;
import com.javaboard.domain.board.BoardGroup;
import com.javaboard.domain.board.BoardSettings;
import com.javaboard.domain.board.DeletedCommentDisplay;
import com.javaboard.domain.common.ImageType;
import com.javaboard.domain.link.LinkSummary;
import com.javaboard.domain.link.PostLink;
import com.javaboard.domain.logo.SiteLogo;
import com.javaboard.domain.member.User;
import com.javaboard.domain.member.UserProfile;
import com.javaboard.domain.security.AdminRole;
import com.javaboard.domain.security.AdminUser;
import com.javaboard.domain.security.AclPermission;
import com.javaboard.domain.security.AclPolicy;
import com.javaboard.domain.security.AclSubjectType;
import com.javaboard.repository.board.BoardGroupRepository;
import com.javaboard.repository.board.BoardRepository;
import com.javaboard.repository.logo.SiteLogoRepository;
import com.javaboard.repository.member.UserRepository;
import com.javaboard.repository.security.AdminUserRepository;
import com.javaboard.service.logo.SiteLogosChangedEvent;
import com.javaboard.service.settings.siteicon.SiteIconStore;
import com.javaboard.support.TestPictures;
import com.javaboard.support.WebIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;

import static com.javaboard.support.TextOrder.inOrder;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 코어와 합친 2cpu 화면: 머리글 로고, 사이드바(로그인 카드·프로필·메뉴), 바닥글, 게시판·로그인 화면, 관리자 화면 로고.
 * 코어를 올릴 때 사이트가 쓰는 코어 조각·모델 값이 바뀌어 화면이 깨지는지 여기서 잡습니다. 아이디는 "screens-"로 시작.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TwoCpuScreensWebTest extends WebIntegrationTest {

    private static final String PASSWORD = "Screens!pass1";

    @Autowired
    private SiteLogoRepository logos;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private SiteIconStore pictures;

    @Autowired
    private UserRepository users;

    @Autowired
    private BoardGroupRepository boardGroups;

    @Autowired
    private BoardRepository boards;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private AdminUserRepository adminUsers;

    @BeforeAll
    void seed() {
        if (users.findByUsername("screens-member").isPresent()) {
            return;
        }
        var writer = transactions.execute(status -> {
            var member = users.save(new User("screens-member", passwordEncoder.encode(PASSWORD)));
            entityManager.persist(new UserProfile(member, "화면회원"));
            adminUsers.save(new AdminUser(users.save(new User("screens-admin", passwordEncoder.encode(PASSWORD))),
                    AdminRole.SUPER_ADMIN));
            return member;
        });
        var group = boardGroups.save(new BoardGroup("screens_group", "화면 그룹", 0, true));
        var open = boards.save(new Board(group, "screens_open",
                new BoardSettings("누구나 게시판", null, 15, DeletedCommentDisplay.SHOW_TEXT, 0, true)));
        var members = boards.save(new Board(group, "screens_members",
                new BoardSettings("회원 게시판", null, 15, DeletedCommentDisplay.SHOW_TEXT, 1, true)));
        // 레벨 1은 방문자까지 모두, 레벨 2는 회원(AclSubjectType.LEVEL).
        for (var permission : new AclPermission[]{AclPermission.LIST, AclPermission.READ}) {
            aclPolicyRepository.save(AclPolicy.allow("BOARD", String.valueOf(open.getId()), permission, AclSubjectType.LEVEL, "1"));
            aclPolicyRepository.save(AclPolicy.allow("BOARD", String.valueOf(members.getId()), permission, AclSubjectType.LEVEL, "2"));
        }
        transactions.executeWithoutResult(status -> {
            var article = Article.post(open, writer, "화면을 볼 글", "본문입니다.", false);
            entityManager.persist(article);
            article.startThread();
        });
    }

    @Test
    void theHomePageHasTheLogoTheSidebarAndTheFooter() throws Exception {
        var page = get(browser(), "/");
        assertThat(page.statusCode()).isEqualTo(200);
        var html = page.body();
        assertThat(html).satisfies(inOrder("id=\"site-header\"", "twocpu-header", "/site-ui/2cpu-logo",
                "id=\"site-sidebar\"", "id=\"site-footer\"", "twocpu-footer"));
        assertThat(html).contains("/site-ui/custom-").containsOnlyOnce("id=\"site-sidebar\"");
        var logo = get(browser(), "/site-ui/2cpu-logo.svg");
        assertThat(logo.statusCode()).isEqualTo(200);
        assertThat(logo.headers().firstValue("Content-Type")).contains("image/svg+xml");
        // 그림 주소를 바로 열면 브라우저가 문서로 읽으므로 선과 색만 있음(스크립트·링크·글꼴 없음).
        assertThat(logo.body()).startsWith("<svg ").doesNotContain("<script", "href", "<style", "<text", "<image");
    }

    /** 관리자 > 방문자 통계의 체크가 이 사이트의 사이드바에서도 듣는지: 켜면 메뉴 아래에 오늘·이번 달, 끄면 없음. */
    @Test
    void theVisitorNumbersStandUnderTheMenuWhenTheAdministratorShowsThem() throws Exception {
        assertThat(showVisitors(true).statusCode()).isEqualTo(200);
        try {
            var html = get(browser(), "/").body();
            assertThat(html).satisfies(inOrder("id=\"board-menu\"", "id=\"site-stats\"", "id=\"site-footer\""));
            assertThat(part(html, "site-stats", "</section>")).containsPattern("오늘 방문자 <span>[\\d,]+명</span>")
                    .containsPattern("이번 달 방문자 <span>[\\d,]+명</span>").doesNotContain("현재 접속자");
        } finally {
            assertThat(showVisitors(false).statusCode()).isEqualTo(200);
        }
        assertThat(get(browser(), "/").body()).doesNotContain("id=\"site-stats\"");
    }

    private java.net.http.HttpResponse<String> showVisitors(boolean show) throws Exception {
        return sendJson("PUT", "/api/admin/visit-stats/sidebar", "screens-admin", PASSWORD, "{\"show\":" + show + "}");
    }

    /** 사이드바를 이 사이트가 바꿔 쓰므로, 코어의 오늘의 링크 상자가 거기 있는지 봅니다. 첫 화면에 상자가 있으면 거기서는 숨음. */
    @Test
    void theSidebarHasTheLinksOfTheDay() throws Exception {
        var now = Instant.now();
        var rows = transactions.execute(status -> {
            var article = Article.post(boards.findByCode("screens_open").orElseThrow(), users.findByUsername("screens-member").orElseThrow(),
                    "링크가 있는 글", "https://news.screens.example.com/a", false);
            entityManager.persist(article);
            article.startThread();
            var summary = new LinkSummary("screens-link");
            summary.tried(now, now, false, "화면신문", "화면 링크 제목", "화면 링크 요약");
            entityManager.persist(summary);
            var link = new PostLink(article.getId(), article.getBoard().getId(), "screens-link", "https://news.screens.example.com/a", "news.screens.example.com", now);
            entityManager.persist(link);
            return List.of(summary, link);
        });
        siteSettings().set("link_summary.enabled", true);
        try {
            assertThat(get(browser(), "/boards/screens_open").body())
                    .satisfies(inOrder("id=\"site-sidebar\"", "id=\"board-menu\"", "id=\"today-links-side\"", "화면 링크 제목", "id=\"site-footer\""));
            siteSettings().set("home.rows", "recent2\nlinks");
            assertThat(get(browser(), "/").body()).contains("id=\"today-links\"", "화면 링크 요약").doesNotContain("id=\"today-links-side\"");
            siteSettings().set("home.rows", "");
            assertThat(get(browser(), "/").body()).contains("id=\"today-links-side\"").doesNotContain("id=\"today-links\"");
        } finally {
            siteSettings().restore();
            transactions.executeWithoutResult(status -> rows.forEach(row -> entityManager.remove(entityManager.merge(row))));
        }
    }

    /** 관리자 > 로고 관리에서 올린 로고가 기간 동안 2cpu 로고 자리에 나오고(휴대폰 그림은 휴대폰에서만), 없어지면 2cpu 로고로 돌아옴. */
    @Test
    void aLogoWithAPeriodTakesThePlaceOfTheSitesOwn() throws Exception {
        String picture = pictures.store(TestPictures.png(300, 60), ImageType.PNG);
        String phonePicture = pictures.store(TestPictures.png(150, 60), ImageType.PNG);
        String shown = "src=\"/site-icons/" + picture + "\" alt=\"2cpu.co.kr\" class=\"twocpu-logo\"";
        var logo = new SiteLogo();
        logo.show("설날", picture, null, null, true);
        changeLogos(() -> logos.save(logo));
        try {
            assertThat(get(browser(), "/").body()).contains(shown).doesNotContain("<source");

            logo.show("설날", picture, phonePicture, null, null, true);
            changeLogos(() -> logos.save(logo));
            assertThat(get(browser(), "/").body()).contains(shown,
                    "<source media=\"(max-width: 639px)\" srcset=\"/site-icons/" + phonePicture + "\">");
        } finally {
            changeLogos(logos::deleteAll);
        }
        assertThat(get(browser(), "/").body()).contains("/site-ui/2cpu-logo").doesNotContain(picture);
    }

    /** 관리자 화면처럼 바꾸고 알림(기억해 둔 로고를 다시 읽음). */
    private void changeLogos(Runnable change) {
        transactions.executeWithoutResult(status -> {
            change.run();
            events.publishEvent(new SiteLogosChangedEvent());
        });
    }

    /**
     * custom.css의 상자 제목 띠와 세로줄은 코어 화면이 상자 첫 줄에 두는 제목(.box-title), 최근 게시글의 게시판 이름·글쓴이·시각 순서,
     * 상자 바로 위의 게시판 이름에 기댑니다. 그려진 모양은 TwoCpuBoxesBrowserTest가 보고, 여기서는 코어의 PR 검사(브라우저 없이 돎)에서도
     * 바뀐 것을 잡습니다.
     */
    @Test
    void theCoreScreensKeepWhatTheBoxesLeanOn() throws Exception {
        var newest = part(get(browser(), "/").body(), "recent-posts", "</section>");
        assertThat(newest).containsPattern("border-b[^\"]*\">\\s*<h2 id=\"recent-posts-title\" class=\"box-title\"")
                .containsPattern("class=\"recent-board [^>]*>[^<]*</span>\\s*<span class=\"(?s:.*?)</span></span>\\s*<span class=\"[^>]*>[0-9:-]+</span>\\s*</a>");
        var list = get(browser(), "/boards/screens_open").body();
        assertThat(list).containsPattern("class=\"board-list-box [^>]*>\\s*<header [^>]*>\\s*<h1 id=\"board-title\" class=\"[^\"]*box-title")
                .contains("class=\"board-list-paper ");
        var post = java.util.regex.Pattern.compile("/boards/screens_open/\\d+").matcher(list);
        assertThat(post.find()).isTrue();
        var view = get(browser(), post.group()).body();
        assertThat(view).containsPattern("class=\"board-name-link box-title [^\"]*w-fit[^>]*>[^<]*</a>\\s*<article class=\"rounded-2xl")
                .containsPattern("id=\"comments-title\" class=\"box-title[^>]*>[^<]*<span class=\"comment-count");
    }

    /** 카카오톡 같은 링크 미리보기에는 배너가 아니라 2cpu 로고 그림이 나옵니다. */
    @Test
    void linkPreviewsShowTheLogo() throws Exception {
        assertThat(get(browser(), "/").body()).containsPattern("property=\"og:image\" content=\"[^\"]+/site-ui/share-picture.png\"");
        var served = get(browser(), "/site-ui/share-picture.png");
        assertThat(served.statusCode()).isEqualTo(200);
        long own = new org.springframework.core.io.ClassPathResource("custom/static/site-ui/share-picture.png").contentLength();
        assertThat(served.headers().firstValueAsLong("Content-Length")).hasValue(own);
    }

    /** 브라우저 탭 아이콘은 코어의 javaboard 아이콘입니다. */
    @Test
    void theTabIconsAreThoseOfJavaboard() throws Exception {
        assertThat(get(browser(), "/").body()).contains("/site-ui/icons/favicon-32", "/site-ui/icons/apple-touch-icon");
        for (var name : List.of("favicon.ico", "favicon-32.png", "favicon-192.png", "apple-touch-icon.png")) {
            var icon = get(browser(), "/site-ui/icons/" + name);
            assertThat(icon.statusCode()).as(name).isEqualTo(200);
            assertThat(new ClassPathResource("custom/static/site-ui/icons/" + name).exists()).as(name).isFalse();
            assertThat(icon.headers().firstValueAsLong("Content-Length")).as(name)
                    .hasValue(new ClassPathResource("static/site-ui/icons/" + name).contentLength());
        }
    }

    @Test
    void visitorsSeeTheLoginLinksAndOnlyTheBoardsTheyMayRead() throws Exception {
        var html = get(browser(), "/").body();
        var login = part(html, "login-card", "</section>");
        // 방문자에게는 로그인 버튼 하나만(회원가입은 로그인 화면에 있음).
        assertThat(login).contains("href=\"/login\"").doesNotContain("href=\"/register\"");
        assertThat(html).doesNotContain("id=\"profile-card\"", "id=\"site-stats\"");
        var menu = part(html, "board-menu", "</nav>");
        assertThat(menu).contains("누구나 게시판").doesNotContain("회원 게시판");
        // 휴대폰은 메뉴가 접혀 있고 화면 아래 막대의 게시판으로 엶(javaboard fragments/phone-bar), 그 옆에 로그인. 머리글에는 로고뿐.
        assertThat(html.split("id=\"board-menu-toggle\"", -1)).hasSize(2);
        assertThat(part(html, "phone-bar", "</nav>")).contains("href=\"/login\"",
                "id=\"board-menu-toggle\" aria-controls=\"board-menu\" aria-expanded=\"false\" hidden");
        assertThat(part(html, "site-header", "</header>")).doesNotContain("href=\"/login\"", "<button");
    }

    @Test
    void theSiteCssSizesTheSidebarByTheLayoutIdsAndDropsTheLoginBox() throws Exception {
        var html = get(browser(), "/").body();
        assertThat(html).contains("id=\"site-columns\"", "id=\"site-main-column\"", "id=\"site-sidebar-column\"");
        var matcher = java.util.regex.Pattern.compile("href=\"(/site-ui/custom-[^\"]+\\.css)\"").matcher(html);
        assertThat(matcher.find()).isTrue();
        var css = get(browser(), matcher.group(1)).body();
        assertThat(css).contains("#site-columns { grid-template-columns: minmax(0, 1fr) 200px; }", "#login-card {")
                .doesNotContain(":has(> div > #site-sidebar)");
    }

    @Test
    void theSiteColourComesFromTheCoreColourVariablesAndSmallTextIsForWideScreensOnly() throws Exception {
        var html = get(browser(), "/").body();
        var custom = java.util.regex.Pattern.compile("href=\"(/site-ui/custom-[^\"]+\\.css)\"").matcher(html);
        var site = java.util.regex.Pattern.compile("href=\"(/site-ui/site-[^\"]+\\.css)\"").matcher(html);
        assertThat(custom.find()).isTrue();
        assertThat(site.find()).isTrue();
        // 코어 화면이 대표 색 변수를 읽어야 2cpu 색이 버튼·링크에 함께 적용됨(코어 클래스 이름에 기대지 않음).
        assertThat(get(browser(), site.group(1)).body()).contains("var(--brand-600)");
        var css = get(browser(), custom.group(1)).body();
        assertThat(css).contains("[data-theme=\"2cpu-custom-01\"] {", "--brand-600: #2459b8;",
                "[data-theme=\"flowbite-2cpu\"] {", "--brand-600: #2e66d0;");
        // 대표 색 버튼(글쓰기 등)은 다른 버튼과 같은 모양(흰 바탕·회색 테두리·검정 글자). 대표 색 값은 변수로만 쓰고,
        // indigo는 그 버튼을 고르는 코어 클래스 이름(bg-indigo-600)으로만 나옴.
        assertThat(get(browser(), site.group(1)).body()).contains("button.bg-indigo-600{background-color:var(--jb-page)");
        assertThat(css.replace("bg-indigo-600", "")).doesNotContain("indigo");
        // 처음 값(custom/application.yml의 default-theme)이라 화면이 이 테마로 그려짐.
        assertThat(html).contains("data-theme=\"2cpu-custom-01\"");
        // 넓은 화면 15px은 javaboard 기본(site.css)에 있음.
        assertThat(get(browser(), site.group(1)).body()).contains("html{font-size:15px}");
        // 본문 쪽 닉네임 앞의 회원 레벨 표시는 모두 숨김(사이드바 프로필 카드만 남김).
        assertThat(css).contains("#content .level-mark { display: none; }");
    }

    @Test
    void membersSeeTheirLevelAndNicknameButNotTheirUsername() throws Exception {
        var client = browser();
        loginMember(client, "screens-member", PASSWORD);
        var html = get(client, "/").body();
        var profile = part(html, "profile-card", "id=\"board-menu\"");
        // 레벨은 흐린 "Lv 2"(코어 fragments/level :: own), 그 아래 닉네임. 읽어 주는 프로그램에는 "레벨 2".
        assertThat(profile).satisfies(inOrder("aria-hidden=\"true\">Lv 2</span>", "레벨 2</span>", "profile-nickname", "화면회원"))
                .doesNotContain("screens-member");
        assertThat(html).doesNotContain("id=\"login-card\"");
        assertThat(part(html, "board-menu", "</nav>")).contains("누구나 게시판", "회원 게시판");
        // 휴대폰에서는 프로필 카드가 메뉴 안에 접혀 있어, 화면 아래의 막대에 알림·쪽지·마이페이지를 둠(로그인 대신).
        assertThat(part(html, "phone-bar", "</nav>")).contains("message-link", "notification-link", "id=\"board-menu-toggle\"", "href=\"/my\"")
                .doesNotContain("href=\"/login\"");
    }

    @Test
    void theFooterLeavesOutThePointPolicyAndTheServiceTimeZone() throws Exception {
        var html = get(browser(), "/").body();
        var footer = part(html, "site-footer", "</footer>");
        // 휴대폰이 아닌 쪽은 바닥글이 늘 보이고, 메뉴 안의 "사이트 정보"(휴대폰용)는 넣지 않음.
        assertThat(footer).contains("twocpu-footer-top").doesNotContain("/legal/points", "id=\"site-time\"", "data-fold-src");
        assertThat(html).doesNotContain("id=\"site-info\"", "data-fold-toggle");
    }

    @Test
    void aPhonesPageLeavesTheFootersContentsOutAndLoadsThemWhenOpened() throws Exception {
        var phone = java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/"))
                .header("Accept", "text/html")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) Chrome/131.0 Mobile Safari/537.36").GET().build();
        var html = browser().send(phone, java.net.http.HttpResponse.BodyHandlers.ofString()).body();
        // 휴대폰 쪽에는 바닥글이 없고, 사이드바 메뉴 아래의 "사이트 정보"가 누를 때 내용을 받아 옴.
        assertThat(html).doesNotContain("id=\"site-footer\"", "twocpu-footer-top", "/legal/privacy");
        var info = part(html, "site-info", "</section>");
        assertThat(info).contains("data-fold-toggle aria-controls=\"site-info-body\"", "data-fold-src=\"/site-footer\"",
                "id=\"site-info-body\" class=\"hidden\"");
        // 누르면 받아 오는 내용(javaboard /site-footer)은 2cpu 바닥글의 content 조각.
        var content = get(browser(), "/site-footer").body();
        assertThat(content).contains("twocpu-footer-top", "/legal/privacy", "current-visitors")
                .doesNotContain("<html", "/legal/points", "id=\"site-footer\"");
    }

    @Test
    void boardAndLoginPagesUseTheSiteFrame() throws Exception {
        for (var path : new String[]{"/boards/screens_open", "/login"}) {
            var page = get(browser(), path);
            assertThat(page.statusCode()).as(path).isEqualTo(200);
            assertThat(page.body()).as(path).contains("twocpu-header", "twocpu-footer");
        }
    }

    @Test
    void theMenuMarksTheBoardBeingReadAndTheSiteCssHighlightsIt() throws Exception {
        var menu = part(get(browser(), "/boards/screens_open").body(), "board-menu", "</nav>");
        assertThat(menu).containsPattern("href=\"/boards/screens_open\"[^>]*aria-current=\"page\"");
        assertThat(part(get(browser(), "/").body(), "board-menu", "</nav>")).doesNotContain("aria-current");
        assertThat(java.nio.file.Files.readString(java.nio.file.Path.of("custom/static/site-ui/custom.css")))
                .contains("#board-menu a.block.rounded-md[aria-current=\"page\"]");
    }

    @Test
    void theAdminPagesShowThe2cpuLogoInsteadOfJavaboards() throws Exception {
        var login = get(browser(), "/admin/login");
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(login.body()).contains("2cpu-logo").doesNotContain("javaboard <span");
        var admin = browser();
        login(admin, "screens-admin", PASSWORD);
        var page = get(admin, "/admin/dashboard");
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("2cpu-logo").doesNotContain("javaboard <span");
    }

    @Test
    void theAdminPagesFollowThe2cpuThemesColours() throws Exception {
        // 관리자 화면은 custom.css를 읽지 않고, javaboard가 테마 규칙의 변수만 골라 보낸 것을 읽음.
        var login = get(browser(), "/admin/login").body();
        assertThat(login).contains("data-theme=\"2cpu-custom-01\"", "/site-ui/admin-theme.css").doesNotContain("/site-ui/custom");
        var css = get(browser(), "/site-ui/admin-theme.css").body();
        assertThat(css).contains("[data-theme=\"2cpu-custom-01\"]{", "--brand-600:#2459b8;", "--rounded-box:4px;",
                "[data-theme=\"flowbite-2cpu\"]{", "--brand-600:#2e66d0;").doesNotContain("font-size", "display");
    }

    /** 관리자 > 사이트 설정의 사이트 테마에 2cpu 테마 둘이 이름으로 있고, 고르면 회원 화면과 관리자 화면이 그 테마로 그려집니다. */
    @Test
    void theSettingsOfferBoth2cpuThemesAndTheChosenOneIsDrawn() throws Exception {
        var settings = send(request("/api/admin/settings", "screens-admin", PASSWORD));
        assertThat(JsonPath.<List<String>>read(settings.body(), "$[?(@.settingKey == 'site.theme')].choices[*].label"))
                .contains("2cpu-custom-01 (사이트 테마)", "Flowbite 2cpu (사이트 테마)");
        siteSettings().set("site.theme", "flowbite-2cpu");
        try {
            for (var path : List.of("/", "/admin/login")) {
                assertThat(get(browser(), path).body()).as(path).contains("data-theme=\"flowbite-2cpu\"");
            }
        } finally {
            siteSettings().restore();
        }
    }

    /** html에서 id가 {@code id}인 요소가 시작하는 곳부터 {@code end}(처음 나오는 닫는 태그)까지. */
    private static String part(String html, String id, String end) {
        var start = html.indexOf("id=\"" + id + "\"");
        if (start < 0) {
            throw new AssertionError("No id=\"" + id + "\" in the page");
        }
        return html.substring(start, html.indexOf(end, start));
    }
}
