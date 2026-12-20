package com.javaboard.sites.twocpu;

import com.javaboard.domain.board.Board;
import com.javaboard.domain.board.BoardGroup;
import com.javaboard.domain.board.BoardSettings;
import com.javaboard.domain.board.DeletedCommentDisplay;
import com.javaboard.domain.member.User;
import com.javaboard.domain.member.UserProfile;
import com.javaboard.domain.security.AdminRole;
import com.javaboard.domain.security.AdminUser;
import com.javaboard.domain.security.AclPermission;
import com.javaboard.domain.security.AclPolicy;
import com.javaboard.domain.security.AclSubjectType;
import com.javaboard.repository.board.BoardGroupRepository;
import com.javaboard.repository.board.BoardRepository;
import com.javaboard.repository.member.UserRepository;
import com.javaboard.repository.security.AdminUserRepository;
import com.javaboard.security.menu.AdminMenuRegistry;
import com.javaboard.support.WebIntegrationTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 코어와 합친 2cpu 화면: 머리글 로고, 사이드바(로그인 카드·프로필·메뉴), 바닥글, 게시판·로그인 화면, CUSTOM 관리 메뉴.
 * 코어를 올릴 때 사이트가 쓰는 코어 조각·모델 값이 바뀌어 화면이 깨지는지 여기서 잡습니다. 아이디는 "screens-"로 시작.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TwoCpuScreensWebTest extends WebIntegrationTest {

    private static final String PASSWORD = "Screens!pass1";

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
    private AdminMenuRegistry adminMenus;

    @Autowired
    private AdminUserRepository adminUsers;

    @BeforeAll
    void seed() {
        if (users.findByUsername("screens-member").isPresent()) {
            return;
        }
        transactions.executeWithoutResult(status -> {
            var member = users.save(new User("screens-member", passwordEncoder.encode(PASSWORD)));
            entityManager.persist(new UserProfile(member, "화면회원"));
            adminUsers.save(new AdminUser(users.save(new User("screens-admin", passwordEncoder.encode(PASSWORD))),
                    AdminRole.SUPER_ADMIN));
            adminUsers.save(new AdminUser(users.save(new User("screens-limited", passwordEncoder.encode(PASSWORD))),
                    AdminRole.ADMIN));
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
    }

    @Test
    void theHomePageHasTheLogoTheSidebarAndTheFooter() throws Exception {
        var page = get(browser(), "/");
        assertThat(page.statusCode()).isEqualTo(200);
        var html = page.body();
        assertThat(html).containsSubsequence("id=\"site-header\"", "twocpu-header", "/site-ui/2cpu-logo",
                "id=\"site-sidebar\"", "id=\"site-footer\"", "twocpu-footer");
        assertThat(html).contains("/site-ui/custom-").containsOnlyOnce("id=\"site-sidebar\"");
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
        // 휴대폰은 메뉴가 접혀 있고 머리글 오른쪽의 메뉴 아이콘 하나로 엶(javaboard site-ui/common.js), 그 옆에 로그인 아이콘.
        assertThat(html.split("id=\"board-menu-toggle\"", -1)).hasSize(2);
        var actions = part(html, "site-header-actions", "</div>");
        assertThat(actions).contains("href=\"/login\"", "id=\"board-menu-toggle\" aria-controls=\"board-menu\" aria-expanded=\"false\" hidden");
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
        // 코어 화면이 대표 색 변수를 읽어야 2cpu 파란색이 버튼·링크에 함께 적용됨(코어 클래스 이름에 기대지 않음).
        assertThat(get(browser(), site.group(1)).body()).contains("var(--brand-600)");
        var css = get(browser(), custom.group(1)).body();
        assertThat(css).contains("[data-theme=\"flowbite-2cpu\"] {", "--brand-600: #2e66d0;");
        // 대표 색 버튼(글쓰기 등)은 다른 버튼과 같은 모양(흰 바탕·회색 테두리·검정 글자). 대표 색 값은 변수로만 쓰고,
        // indigo는 그 버튼을 고르는 코어 클래스 이름(bg-indigo-600)으로만 나옴.
        assertThat(get(browser(), site.group(1)).body()).contains("button.bg-indigo-600{background-color:var(--jb-page)");
        assertThat(css.replace("bg-indigo-600", "")).doesNotContain("indigo");
        // 2cpu 테마가 사이트 테마 목록에 있고, 처음 값이라 화면이 그 테마로 그려짐.
        assertThat(html).contains("data-theme=\"flowbite-2cpu\"");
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
        assertThat(profile).contains("화면회원").doesNotContain("screens-member");
        assertThat(html).doesNotContain("id=\"login-card\"");
        assertThat(part(html, "board-menu", "</nav>")).contains("누구나 게시판", "회원 게시판");
        // 휴대폰에서는 프로필 카드가 메뉴 안에 접혀 있어, 머리글 오른쪽에 쪽지·알림 아이콘을 둠(로그인 아이콘 대신).
        assertThat(part(html, "site-header-actions", "</div>")).contains("message-link", "notification-link", "id=\"board-menu-toggle\"")
                .doesNotContain("href=\"/login\"");
    }

    @Test
    void theFooterLeavesOutThePointPolicyAndTheServiceTimeZone() throws Exception {
        var html = get(browser(), "/").body();
        var footer = part(html, "site-footer", "</footer>");
        // 휴대폰이 아닌 쪽은 바닥글이 늘 보이고, 메뉴 안의 "사이트 정보"(휴대폰용)는 넣지 않음.
        assertThat(footer).contains("twocpu-footer-top").doesNotContain("/policies/points", "id=\"site-time\"", "data-fold-src");
        assertThat(html).doesNotContain("id=\"site-info\"", "data-fold-toggle");
    }

    @Test
    void aPhonesPageLeavesTheFootersContentsOutAndLoadsThemWhenOpened() throws Exception {
        var phone = java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/"))
                .header("Accept", "text/html")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) Chrome/131.0 Mobile Safari/537.36").GET().build();
        var html = browser().send(phone, java.net.http.HttpResponse.BodyHandlers.ofString()).body();
        // 휴대폰 쪽에는 바닥글이 없고, 사이드바 메뉴 아래의 "사이트 정보"가 누를 때 내용을 받아 옴.
        assertThat(html).doesNotContain("id=\"site-footer\"", "twocpu-footer-top", "/policies/privacy");
        var info = part(html, "site-info", "</section>");
        assertThat(info).contains("data-fold-toggle aria-controls=\"site-info-body\"", "data-fold-src=\"/site-footer\"",
                "id=\"site-info-body\" class=\"hidden\"");
        // 누르면 받아 오는 내용(javaboard /site-footer)은 2cpu 바닥글의 content 조각.
        var content = get(browser(), "/site-footer").body();
        assertThat(content).contains("twocpu-footer-top", "/policies/privacy", "current-visitors")
                .doesNotContain("<html", "/policies/points", "id=\"site-footer\"");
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
    void theCustomAdminMenuIsRegisteredAndClosedToVisitorsAndMembers() throws Exception {
        assertThat(adminMenus.all()).anySatisfy(menu -> {
            assertThat(menu.key()).isEqualTo("twocpu-home");
            assertThat(menu.label()).isEqualTo("CUSTOM 관리");
        });
        // 상태와 이동할 곳까지 봅니다: 200이 아닌 것만 보면 서버 오류(500)도 통과합니다(javaboard docs/review 02 R07).
        var visitor = get(browser(), "/admin/twocpu-home");
        assertThat(visitor.statusCode()).isEqualTo(302);
        assertThat(visitor.headers().firstValue("Location").orElse("")).endsWith("/admin/login");
        var member = browser();
        loginMember(member, "screens-member", PASSWORD);
        var answer = get(member, "/admin/twocpu-home");
        assertThat(answer.statusCode()).isEqualTo(403);
        assertThat(answer.body()).doesNotContain("twocpu-sections");
    }

    @Test
    void anAdministratorWithoutTheMenuPermissionIsRefused() throws Exception {
        // 사이트 메뉴도 코어 메뉴처럼 관리자별 메뉴 권한을 받습니다(권한을 주지 않은 일반 관리자).
        var admin = browser();
        login(admin, "screens-limited", PASSWORD);
        var answer = get(admin, "/admin/twocpu-home");
        assertThat(answer.statusCode()).isEqualTo(403);
        assertThat(answer.body()).doesNotContain("twocpu-sections");
    }

    @Test
    void administratorsOpenTheCustomAdminPage() throws Exception {
        var admin = browser();
        login(admin, "screens-admin", PASSWORD);
        var page = get(admin, "/admin/twocpu-home");
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("CUSTOM 관리", "id=\"twocpu-sections\"", "로고·색·글자·사이드바 폭");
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
        assertThat(login).contains("data-theme=\"flowbite-2cpu\"", "/site-ui/admin-theme.css").doesNotContain("/site-ui/custom");
        var css = get(browser(), "/site-ui/admin-theme.css").body();
        assertThat(css).contains("[data-theme=\"flowbite-2cpu\"]{", "--brand-600:#2e66d0;").doesNotContain("font-size", "display");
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
