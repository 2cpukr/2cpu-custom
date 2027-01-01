package com.javaboard.sites.twocpu;

import com.javaboard.domain.board.Article;
import com.javaboard.domain.board.Board;
import com.javaboard.domain.board.BoardGroup;
import com.javaboard.domain.board.BoardSettings;
import com.javaboard.domain.board.DeletedCommentDisplay;
import com.javaboard.domain.member.User;
import com.javaboard.domain.security.AclPermission;
import com.javaboard.domain.security.AclPolicy;
import com.javaboard.domain.security.AclSubjectType;
import com.javaboard.service.member.icon.MemberIconSettings;
import com.javaboard.support.BrowserTest;
import com.javaboard.support.BrowserTestSupport;
import com.javaboard.support.SiteAddresses;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 2cpu-custom-01 테마의 상자가 반듯합니다(custom.css): 상자마다 제목이 같은 높이의 옅은 띠에 있고, 최근 게시글의 글쓴이와 시각은 세로줄이
 * 맞고, 쪽을 옮겨도 글자와 상자와 창의 오른쪽 끝이 같은 자리에 있고, 글 목록의 줄이 낮고, 메뉴 맨 위의 바로가기가 프로필 카드의 아이콘과 줄이 맞고, 머리글
 * 아래에 선이 없고, 바닥글은 옅고 작은 글자이고, 어느 화면에도 눈부신 흰 면이 없습니다. 코어 화면의 클래스에 기대는 모양이라 코어가 바뀌면 여기서 실패합니다. 먼저 있던 테마 flowbite-2cpu는 자기 모양 그대로입니다. 아이디는 "browser-box-", 게시판 코드는 "box_"로 시작.
 */
@BrowserTest
class TwoCpuBoxesBrowserTest extends BrowserTestSupport {

    private static final String PHONE = "Mozilla/5.0 (Linux; Android 15) Chrome/131.0 Mobile Safari/537.36";
    private static final String MEMBER = "browser-box-member";
    private static final String PASSWORD = "Br0wser!box";
    private static final String SHORTCUT_ROWS = "new Set([...document.querySelectorAll('.quick-icon')].map(icon => icon.offsetTop)).size";
    private static final String LIST = "/boards/box_one";
    /** 테마의 바탕색(--jb-page #f5f7fa). */
    private static final Color GROUND = new Color(245, 247, 250);

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ApplicationContext application;

    private String post;

    @BeforeAll
    void seed() {
        var member = members().member(MEMBER, PASSWORD, "상자회원");
        post = transactions.execute(status -> {
            // 첫 화면의 게시판 상자는 메뉴의 앞쪽 게시판만 나오므로 맨 앞 그룹으로.
            var group = new BoardGroup("box_group", "상자 그룹", -50, true);
            entityManager.persist(group);
            for (var permission : List.of(AclPermission.LIST, AclPermission.READ)) {
                entityManager.persist(AclPolicy.allow("BOARD_GROUP", String.valueOf(group.getId()), permission, AclSubjectType.LEVEL, "1"));
            }
            // 쪽이 여섯인 게시판. 다른 글보다 먼저 써서 첫 화면의 최근 게시글 맨 위에는 오지 않음.
            var pages = new Board(group, "box_pages", new BoardSettings("쪽 많은 게시판", null, 5, DeletedCommentDisplay.SHOW_TEXT, 50, true));
            entityManager.persist(pages);
            for (int n = 1; n <= 30; n++) {
                write(pages, member, "쪽 글 " + n);
            }
            var first = write(board(group, "box_one", "상자 하나"), member, "짧은 글");
            write(board(group, "box_two", "상자 둘"), member, "제목이 길어서 한 줄에 다 들어가지 않는 글입니다. ".repeat(4));
            write(board(group, "box_long", "이름이 아주 긴 상자 게시판"), member, "이름이 긴 게시판의 글");
            return LIST + "/" + first.getId();
        });
    }

    private Board board(BoardGroup group, String code, String name) {
        var board = new Board(group, code, new BoardSettings(name, null, 15, DeletedCommentDisplay.SHOW_TEXT, 0, true));
        entityManager.persist(board);
        return board;
    }

    private Article write(Board board, User member, String title) {
        var article = Article.post(board, member, title, "본문입니다.", false);
        entityManager.persist(article);
        article.startThread();
        return article;
    }

    @Test
    void everyBoxHasItsTitleOnTheSameStrip() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        screenshot("2cpu-boxes-home");
        var strip = strip("#recent-posts > :first-child");
        assertThat(strip).as("a tinted strip").doesNotContain("rgb(255, 255, 255)", "rgba(0, 0, 0, 0)");
        assertThat(strip("[data-board=box_one] > :first-child")).as("a board's box").isEqualTo(strip);
        page.navigate(LIST);
        assertThat(strip(".board-list-box > header")).as("list").isEqualTo(strip);
        page.navigate(post);
        assertThat(strip("#content > .board-name-link")).as("post").isEqualTo(strip);
        // 댓글은 글과 한 상자라 띠가 없고, 제목도 남색이 아니라 흐리고 보통 굵기.
        assertThat(page.locator("#content > article > #comments")).hasCount(1);
        assertThat(strip("#comments-title")).as("comments").contains("rgba(0, 0, 0, 0)").doesNotContain(strip.substring(strip.lastIndexOf("rgb")));
        assertThat(page.locator("#comments-title")).hasCSS("font-weight", "400");
    }

    /** 띠의 높이와 바탕, 제목의 색과 굵기. */
    private String strip(String selector) {
        return (String) page.locator(selector).evaluate("""
                strip => {
                    const title = getComputedStyle(strip.matches(".box-title") ? strip : strip.querySelector(".box-title"));
                    return [Math.round(strip.getBoundingClientRect().height), getComputedStyle(strip).backgroundColor,
                        title.color, title.fontWeight].join(" ");
                }""");
    }

    /** 쪽 번호에는 칸의 선도 위의 가로선도 없고, 지금 쪽만 옅은 동그라미에 있습니다. 휴대폰의 칸은 손가락 크기 그대로. */
    @ParameterizedTest
    @ValueSource(ints = {1280, 820, 390})
    void thePageNumbersHaveNoLinesAndThisPageIsInACircle(int width) {
        openPage(new Browser.NewContextOptions().setViewportSize(width, 800));
        page.navigate("/boards/box_pages?page=3");
        var numbers = page.locator(".board-pagination");
        assertThat(numbers.locator("xpath=..")).hasCSS("border-top-width", "0px");
        for (var part : numbers.locator("> *").all()) {
            assertThat(part).hasCSS("border-top-width", "0px");
            assertThat(part).hasCSS("border-left-width", "0px");
        }
        var current = numbers.locator("[aria-current=page]");
        assertThat(current).hasText("3");
        assertThat(current).hasCSS("box-shadow", "none");
        var box = current.boundingBox();
        if (width >= 640) {
            assertThat(current).hasCSS("background-color", "rgb(223, 230, 241)");
            assertThat(box.width).as("as wide as it is tall").isEqualTo(box.height);
        } else {
            assertThat((String) current.evaluate("part => getComputedStyle(part).backgroundImage")).contains("rgb(223, 230, 241)");
            assertThat(box.height).isGreaterThanOrEqualTo(44);
        }
        assertThat(numbers.locator("a").first()).hasCSS("background-image", "none");
        screenshot("2cpu-page-numbers-" + width);
    }

    @Test
    void goingBetweenAListAndAPostMovesNeitherTheNameNorTheBox() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate(LIST);
        var list = place("#board-title a", ".board-list-paper");
        page.navigate(post);
        assertThat(place("#content > .board-name-link", "#content > article")).isEqualTo(list);
    }

    /** 상자 제목과 그 아래 글이 어느 쪽에서나 같은 자리에서 시작해, 첫 화면과 글 사이를 오갈 때 글자가 옆으로 움직이지 않습니다. */
    @ParameterizedTest
    @ValueSource(ints = {1280, 820, 390})
    void theWordsOfEveryPageBeginOnOneLine(int width) {
        openPage(new Browser.NewContextOptions().setViewportSize(width, 800));
        signInAs(MEMBER, PASSWORD);
        var begins = begin("#recent-posts-title");
        assertThat(begin("#recent-posts .post-title")).as("a newest post").isEqualTo(begins);
        assertThat(begin("[data-board=box_one] .post-title")).as("a board's post").isEqualTo(begins);
        page.navigate(post);
        assertThat(begin("#content > article h1")).as("post").isEqualTo(begins);
        assertThat(begin("#comments-title")).as("comments").isEqualTo(begins);
        page.navigate("/my");
        assertThat(begin("#content .box-title")).as("my page").isEqualTo(begins);
        page.navigate("/search?q=box");
        assertThat(begin("#search-title")).as("search").isEqualTo(begins);
        if (width == 1280) {
            page.navigate(LIST);
            assertThat(begin("#board-title a")).as("list").isEqualTo(begins);
        }
    }

    /** 글자가 시작하는 자리(왼쪽 끝에서 몇 px). */
    private Object begin(String selector) {
        return page.locator(selector).first().evaluate("""
                part => {
                    const words = document.createRange();
                    words.selectNodeContents(part);
                    return String(Math.round(words.getBoundingClientRect().left * 10) / 10);
                }""");
    }

    /** 짧은 쪽에도 스크롤 막대의 자리가 바탕색으로 있어 창의 오른쪽 끝이 그대로이고, 약관을 여는 동안에는 뒤 화면이 멈춥니다. */
    @Test
    void theRightEdgeOfTheWindowIsTheSameOnAShortPage() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 2000));
        page.navigate("/register");
        var window = page.locator("html");
        assertThat(window).hasCSS("overflow-y", "scroll");
        assertThat(window).hasCSS("background-color", "rgb(245, 247, 250)");
        page.locator("[data-policy-dialog]").first().click();
        // 창에 스크롤을 두면 body의 overflow: hidden이 뒤 화면을 멈추지 못합니다.
        assertThat(window).hasCSS("overflow-y", "visible");
        page.locator(".policy-dialog [data-close]").first().click();
        assertThat(window).hasCSS("overflow-y", "scroll");
    }

    /** 제목 아래에 검색칸이 이어지는 검색 화면은 제목만 띠에 있고, 검색칸은 띠 아래에 온전한 너비로 있습니다(휴대폰에는 띠가 없음). */
    @Test
    void theSearchScreenHasOnlyItsTitleOnTheStrip() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        var strip = strip("#recent-posts > :first-child");
        page.navigate("/search?q=box");
        assertThat(strip("#search-title")).isEqualTo(strip);
        assertThat((Boolean) page.evaluate("""
                () => {
                    const [title, form, box] = ["#search-title", "#search-title + form", "#content section"]
                        .map(part => document.querySelector(part).getBoundingClientRect());
                    return form.top >= title.bottom + 8 && form.width > box.width - 60 && Math.abs(title.width - box.width) < 3;
                }""")).isTrue();
    }

    /** 어느 화면에도 흰 면이 없습니다(닫혀 있는 창 포함): 상자, 머리글, 버튼, 입력칸이 모두 바깥 바탕과 같은 옅은 색. 새 화면은 저절로 들어감. */
    @ParameterizedTest
    @ValueSource(strings = {"visitor", "member"})
    void noScreenHasAWhiteSurface(String who) {
        for (var feature : List.of("point.enabled", "point.gift_enabled", "minigame.snail.enabled", "member.collection_enabled",
                "site.collection_enabled")) {
            siteSettings().put(feature, "true");
        }
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        if (who.equals("member")) {
            signInAs(MEMBER, PASSWORD);
        }
        // 없는 것을 찾는 주소는 404로 답하는 사이트의 안내 화면입니다.
        expectStatus(404);
        expectStatus(406);
        var addresses = new ArrayList<>(SiteAddresses.screens(application, false));
        addresses.addAll(List.of(LIST, post, "/search?q=box"));
        var white = new ArrayList<String>();
        for (var address : addresses) {
            var answer = page.navigate(address);
            if (answer != null && answer.headers().getOrDefault("content-type", "").startsWith("text/html")) {
                for (var surface : (List<?>) page.evaluate(WHITE)) {
                    white.add(address + ": " + surface);
                }
            }
        }
        assertThat(white).isEmpty();
    }

    /** 바탕이 흰 부분. 화면에 없는 입력칸과 다른 테마의 색을 보이는 견본(글 모음 꾸미기)은 뺍니다. */
    private static final String WHITE = """
            () => {
                const paint = document.createElement("canvas").getContext("2d", {willReadFrequently: true});
                return [...document.querySelectorAll("*")].filter(part => {
                    paint.clearRect(0, 0, 1, 1);
                    paint.fillStyle = getComputedStyle(part).backgroundColor;
                    paint.fillRect(0, 0, 1, 1);
                    const [red, green, blue, seen] = paint.getImageData(0, 0, 1, 1).data;
                    return seen > 100 && Math.min(red, green, blue) > 250
                        && !part.matches("[hidden], input[type=file], body [data-theme] *");
                }).map(part => part.outerHTML.slice(0, 120));
            }""";

    /** 바탕이 흰 닉네임 아이콘은 흰 네모로 뜨지 않고 상자의 바탕색으로 비칩니다. */
    @Test
    void aWhiteIconTakesTheGroundOfItsBox() throws IOException {
        siteSettings().put(MemberIconSettings.ENABLED_KEY, "true");
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        signInAs(MEMBER, PASSWORD);
        page.navigate("/my/profile?edit=icon");
        page.locator("#icon-file").setInputFiles(new FilePayload("icon.png", "image/png", whitePicture()));
        page.locator("#save-icon").click();
        page.waitForURL("**/my/profile?saved");
        page.evaluate("document.querySelector('.profile-toggle')?.click()"); // 접힌 로그인 상자를 폄
        assertThat(middle(page.locator("#profile-card .profile-icon"))).as("own card").isEqualTo(GROUND);
        assertThat(middle(page.locator(".my-face:visible > img"))).as("own page").isEqualTo(GROUND);
        page.navigate(post);
        assertThat(middle(page.locator("article .member-icon").first())).as("a post's author").isEqualTo(GROUND);
    }

    private static byte[] whitePicture() throws IOException {
        var picture = new BufferedImage(160, 40, BufferedImage.TYPE_INT_RGB);
        var pen = picture.createGraphics();
        pen.setColor(Color.WHITE);
        pen.fillRect(0, 0, picture.getWidth(), picture.getHeight());
        pen.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(picture, "png", out);
        return out.toByteArray();
    }

    /** 화면에 보이는 그림 한가운데의 색. */
    private static Color middle(Locator picture) throws IOException {
        var seen = ImageIO.read(new ByteArrayInputStream(picture.screenshot()));
        return new Color(seen.getRGB(seen.getWidth() / 2, seen.getHeight() / 2));
    }

    /** 휴대폰에서 옆으로 미는 같은 그룹의 게시판 버튼은 윗선이 잘리지 않습니다(선이 버튼 안쪽에 있음). */
    @Test
    void theBoardButtonsOnAPhoneHaveTheirWholeLine() {
        openPage(new Browser.NewContextOptions().setViewportSize(390, 800).setUserAgent(PHONE));
        page.navigate(LIST);
        assertThat(page.locator(".board-tabs a:not([aria-current])").first())
                .hasCSS("box-shadow", "rgb(180, 191, 207) 0px 0px 0px 1px inset");
    }

    /** 게시판 이름의 글자와 그 아래 상자가 있는 자리. */
    private String place(String name, String box) {
        return (String) page.evaluate("""
                ([name, box]) => {
                    const words = document.createRange();
                    words.selectNodeContents(document.querySelector(name));
                    const at = shape => [shape.left, shape.top].map(Math.round).join(",");
                    const paper = document.querySelector(box).getBoundingClientRect();
                    return `${at(words.getBoundingClientRect())} ${at(paper)} ${Math.round(paper.width)}`;
                }""", List.of(name, box));
    }

    /** 글 목록의 한 줄은 34px이고 제목이 길어도 같습니다. 먼저 있던 테마는 코어의 줄(41px) 그대로입니다. */
    @Test
    void aLineOfAListIsLowAndTheEarlierThemeKeepsItsOwn() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        for (var list : List.of(LIST, "/boards/box_two", "/recent")) {
            page.navigate(list);
            assertThat(lineHeights()).as(list).allSatisfy(height -> assertThat(height).isBetween(32, 35));
        }
        page.evaluate("document.documentElement.dataset.theme = 'flowbite-2cpu'");
        assertThat(lineHeights()).allSatisfy(height -> assertThat(height).isBetween(39, 43));
    }

    /** 휴대폰의 글 목록은 첫 화면 "최근 게시글"처럼 제목이 한 줄이면 60px, 두 줄이면 81px입니다(코어의 줄 그대로, 두 테마 모두). */
    @ParameterizedTest
    @ValueSource(ints = {320, 360, 412})
    void aLineOfAListOnAPhoneIsAsHighAsInTheNewestPosts(int width) {
        openPage(new Browser.NewContextOptions().setViewportSize(width, 740).setUserAgent(PHONE));
        for (var list : List.of(LIST, "/boards/box_two")) {
            page.navigate(list);
            for (var theme : List.of("2cpu-custom-01", "flowbite-2cpu")) {
                page.evaluate("theme => document.documentElement.dataset.theme = theme", theme);
                assertThat(lineHeights()).as(list + " " + theme).isSubsetOf(59, 60, 61, 80, 81, 82);
            }
        }
    }

    /** 목록에 있는 줄마다의 높이(1px 미만은 버림). */
    @SuppressWarnings("unchecked")
    private List<Integer> lineHeights() {
        var heights = (List<Integer>) page.locator(".article-row").evaluateAll("rows => rows.map(row => Math.floor(row.getBoundingClientRect().height))");
        assertThat(heights).isNotEmpty();
        return heights;
    }

    /** 지난해 글의 긴 날짜(2025-12-25)가 섞여도 두 줄로 꺾이지 않고 오른쪽 끝이 맞습니다. */
    @Test
    void authorsAndTimesOfTheNewestPostsStandInLine() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        assertThat((String) page.locator("#recent-posts").evaluate("""
                box => {
                    const rows = [...box.querySelectorAll("li > a")];
                    const edges = (part, side) => new Set(rows.map(row => Math.round(part(row).getBoundingClientRect()[side]))).size;
                    const author = row => row.querySelector(".recent-board + span"), time = row => row.lastElementChild;
                    const before = `${rows.length > 1} ${edges(author, "left")} ${edges(time, "right")}`;
                    const height = rows[0].offsetHeight;
                    time(rows[0]).textContent = "2025-12-25";
                    return `${before} ${edges(time, "right")} ${rows[0].offsetHeight === height} ${box.scrollWidth <= box.clientWidth}`;
                }""")).isEqualTo("true 1 1 1 true true");
    }

    /** 메뉴는 한 줄에 게시판 둘이고 긴 이름은 한 줄을 다 쓰고 그보다 길면 줄을 바꿉니다. 묶음 사이에는 선이 없고, 묶음 안의 줄보다 넓게 띄웁니다. */
    @Test
    void theMenuHasTwoBoardsOnALineAndNoLineBetweenItsGroups() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        assertThat((String) page.locator("#board-menu").evaluate("""
                menu => {
                    const [one, two, long] = ["one", "two", "long"].map(code => menu.querySelector(`a[href="/boards/box_${code}"]`));
                    const before = `${one.offsetTop === two.offsetTop} ${long.offsetTop > one.offsetTop} ${long.scrollWidth <= long.clientWidth}`;
                    const height = long.offsetHeight;
                    long.textContent = "중고 서버와 워크스테이션 부품 공동구매 이야기방";
                    const wrapped = `${long.offsetHeight > height} ${long.getBoundingClientRect().right <= menu.getBoundingClientRect().right}`;
                    const last = menu.lastElementChild, next = menu.appendChild(last.cloneNode(true));
                    const gap = next.getBoundingClientRect().top - last.getBoundingClientRect().bottom;
                    return `${before} ${wrapped} ${gap} ${getComputedStyle(next).borderTopWidth}`;
                }""")).isEqualTo("true true true true true 18 0px");
    }

    /**
     * 방문자의 로그인은 상자 없이 상자만큼 넓은 버튼 하나이고, 그 아래에 출석체크로 시작하는 메뉴 상자가 있습니다. 휴대폰에서는 로그인이
     * 아래 막대에 있어 막대의 "게시판"을 누르면 출석체크부터 보입니다.
     */
    @Test
    void signingInIsOneWideButton() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        assertThat((String) page.evaluate("""
                () => {
                    const parts = ["#login-card", "#login-card > a", "#board-menu"].map(part => document.querySelector(part));
                    const [card, button, menu] = parts.map(part => part.getBoundingClientRect());
                    return [getComputedStyle(parts[0]).borderTopWidth, card.height, button.height, menu.width - button.width].join(" ");
                }""")).isEqualTo("0px 52 52 0");
        assertThat(gaps("#login-card", "#quick-icons", "#board-menu")).isEqualTo("15 0");
        context.close();

        openPage(new Browser.NewContextOptions().setViewportSize(390, 800).setUserAgent(PHONE));
        page.navigate("/");
        assertThat(page.locator("#quick-icons")).isHidden();
        openPhoneMenu();
        assertThat(page.locator("#login-card")).isHidden();
    }

    /**
     * 바로가기(출석체크·게임·회원순위)는 메뉴 상자의 맨 위 칸이고 그 아래에 상자의 테두리와 같은 얇은 선이 있습니다. 프로필 카드의 아이콘과 같은
     * 칸에 왼쪽부터 놓이고, 다섯이면 한 줄에 고르게 놓이고, 더 많으면 다음 줄로 갑니다. 카드의 아이콘이 둘뿐인 관리자도 같습니다. 로그인하기 전에도 같은 아이콘이(회원순위도)
     * 같은 자리에 그림만 보이고 이름은 마우스를 올리면 나옵니다. 휴대폰은 게시판 화면의 맨 위에 그림만 한 줄이고(이름은 낭독기가 읽음) 칸은 손끝으로 누르기 넉넉합니다.
     */
    @Test
    void theShortcutsStandOnTopOfTheMenuUnderTheIconsOfTheProfileCard() {
        siteSettings().put("minigame.snail.enabled", "true");
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        var visitors = shortcuts();
        assertThat(page.locator("#attendance-link > span").boundingBox().width).as("only the picture").isEqualTo(1);
        signInAs(MEMBER, PASSWORD);
        assertThat(shortcuts()).as("the same before signing in").isEqualTo(visitors);
        assertThat(gaps("#profile-card", "#quick-icons", "#board-menu")).isEqualTo("15 0");
        page.evaluate("document.querySelector('.profile-toggle')?.click()"); // 접힌 로그인 상자를 폄: 메뉴 위로 겹침
        assertThat(shortcutPlaces()).isEqualTo("0-0 1-0 2-0");
        assertThat(borders("#quick-icons")).as("the top of the box").isEqualTo("1px 1px 0px, 4px 4px 0px 0px");
        assertThat(borders("#board-menu")).as("one line under the shortcuts").isEqualTo("1px 1px 1px, 0px 0px 4px 4px");
        var ranking = page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("회원순위").setExact(true));
        assertThat(ranking.locator("span").boundingBox().width).as("only the picture").isEqualTo(1);
        page.evaluate("document.documentElement.dataset.theme = 'flowbite-2cpu'");
        assertThat(page.evaluate(SHORTCUT_ROWS))
                .as("one row in the earlier theme as well").isEqualTo(1);
        page.evaluate("""
                () => {
                    document.documentElement.dataset.theme = "2cpu-custom-01";
                    document.querySelectorAll(".member-actions > :is(.message-link, .notification-link)").forEach(link => link.remove());
                    const row = document.querySelector("#quick-icons");
                    for (let more = 0; more < 2; more++) row.append(row.firstElementChild.cloneNode(true));
                }""");
        assertThat(page.evaluate(SHORTCUT_ROWS)).as("five in one row").isEqualTo(1);
        page.evaluate("""
                () => {
                    const icons = document.querySelector(".member-actions");
                    while (icons.childElementCount < 5) icons.prepend(icons.querySelector("a[href='/my']").cloneNode(true));
                }""");
        assertThat(shortcutPlaces()).as("under the five icons of the card, with 스크랩").isEqualTo("0-0 1-0 2-0 3-0 4-0");
        page.evaluate("document.querySelector('.member-actions').firstElementChild.remove()");
        page.evaluate("document.querySelector('#quick-icons').lastElementChild.after(document.querySelector('#quick-icons').firstElementChild.cloneNode(true))");
        assertThat(shortcutPlaces()).isEqualTo("0-0 1-0 2-0 3-0 0-1 1-1");
        page.evaluate("document.querySelector('#board-menu').remove()");
        assertThat(borders("#quick-icons")).as("without a menu a box of their own").isEqualTo("1px 1px 1px, 4px");
        context.close();

        openPage(new Browser.NewContextOptions().setViewportSize(390, 800).setUserAgent(PHONE));
        page.navigate("/");
        openPhoneMenu();
        visitors = shortcuts();
        signInAs(MEMBER, PASSWORD);
        openPhoneMenu();
        assertThat(shortcuts()).as("the same before signing in").isEqualTo(visitors);
        assertThat((Integer) page.evaluate(SHORTCUT_ROWS)).as("one row").isEqualTo(1);
        assertThat(page.locator("#profile-card")).isHidden();
        assertThat((String) page.evaluate("""
                () => [...new Set([...document.querySelectorAll("#site-sidebar #quick-icons a")]
                    .filter(icon => icon.offsetWidth)
                    .map(icon => `${icon.offsetWidth}x${icon.offsetHeight} ${icon.querySelector("span").offsetWidth}`))].join()"""))
                .as("a fingertip's room for each picture, none for its name").isEqualTo("44x44 1");
    }

    /** 상자의 위·왼쪽·아래 테두리와 모서리. */
    private String borders(String box) {
        return (String) page.locator(box).evaluate("""
                box => {
                    const look = getComputedStyle(box);
                    return `${look.borderTopWidth} ${look.borderLeftWidth} ${look.borderBottomWidth}, ${look.borderRadius}`;
                }""");
    }

    /** 바로가기마다 이름, 그림의 왼쪽 자리와 너비. */
    private String shortcuts() {
        return (String) page.evaluate("""
                () => [...document.querySelectorAll("#quick-icons > a")].map(link => {
                    const icon = link.querySelector("svg").getBoundingClientRect();
                    return `${link.title} ${Math.round(icon.left)} ${icon.width}`;
                }).join(", ")""");
    }

    /** 바로가기마다 놓인 칸과 줄("칸-줄"). 칸은 프로필 카드의 왼쪽 두 아이콘으로 셉니다. */
    private String shortcutPlaces() {
        return (String) page.evaluate("""
                () => {
                    const [above, below] = [".member-actions svg", "#quick-icons svg"].map(icons => [...document.querySelectorAll(icons)]
                        .map(icon => icon.getBoundingClientRect()).filter(icon => icon.width));
                    const step = above[1].left - above[0].left, lines = [...new Set(below.map(icon => icon.top))];
                    return below.map(icon => {
                        const column = (icon.left - above[0].left) / step;
                        return `${Math.abs(column - Math.round(column)) < 0.02 ? Math.round(column) : column}-${lines.indexOf(icon.top)}`;
                    }).join(" ");
                }""");
    }

    /** 위아래로 놓인 것들 사이의 간격(px). */
    private String gaps(String... parts) {
        return (String) page.evaluate("""
                parts => {
                    const places = parts.map(part => document.querySelector(part).getBoundingClientRect());
                    return places.slice(1).map((below, i) => Math.round(below.top - places[i].bottom)).join(" ");
                }""", List.of(parts));
    }

    /**
     * 머리글은 선 없이 이어지고, 컴퓨터에서는 그 위아래 간격이 상자 사이와 같습니다. 휴대폰에서는 어느 화면이든 로고의 위와 아래가 같은 간격이고
     * (태블릿은 머리글 아래에 여백이 더 있음), 화면 아래의 막대는 상자와 같은 선으로 나뉩니다.
     */
    @Test
    void theHeaderHasNoLineAndTheBarOfAPhoneHasOne() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        assertThat(page.locator("#site-header")).hasCSS("border-bottom-width", "0px");
        assertThat((String) page.evaluate("""
                () => {
                    const place = part => part.getBoundingClientRect();
                    const row = [...document.querySelector(".twocpu-header-top").children].map(place).filter(part => part.height);
                    const [main, side] = ["#site-main-column", "#site-sidebar-column"].map(part => place(document.querySelector(part)));
                    return [Math.min(...row.map(part => part.top)), main.top - Math.max(...row.map(part => part.bottom)), side.left - main.right]
                        .map(Math.round).join(" ");
                }""")).isEqualTo("15 15 15");
        context.close();

        openPage(new Browser.NewContextOptions().setViewportSize(390, 800).setUserAgent(PHONE));
        page.navigate("/login");
        assertThat((String) page.evaluate("""
                () => {
                    const [logo, ...parts] = [document.querySelector(".twocpu-logo"), ...document.querySelector("#content").children];
                    const place = logo.getBoundingClientRect(), first = parts.find(part => part.offsetHeight).getBoundingClientRect();
                    return `${place.top} ${first.top - place.bottom}`;
                }""")).isEqualTo("8 8");
        page.setViewportSize(800, 1000);
        assertThat(page.locator("#site-header + div")).hasCSS("padding-top", "16px");
        page.setViewportSize(390, 800);
        // 목록 위: 48px 줄 가운데의 로고, 그 아래 게시판 이름 줄은 아래 막대와 같은 선과 남색, 글은 바로 이어짐.
        page.navigate("/");
        assertThat((String) page.evaluate("""
                () => {
                    const [logo, strip, content] = [".twocpu-logo", "#board-strip", "#content"].map(part => document.querySelector(part).getBoundingClientRect());
                    return [logo.top, strip.top - logo.bottom, content.top - strip.bottom].map(Math.round).join(" ");
                }""")).isEqualTo("8 8 0");
        assertThat(page.locator("#board-strip")).hasCSS("border-bottom", "1px solid rgb(195, 204, 217)");
        assertThat(page.locator("#board-strip [aria-current]")).hasCSS("color", "rgb(34, 52, 95)");
        var header = page.locator("#site-header");
        assertThat(header).hasCSS("border-bottom-width", "0px");
        assertThat(header).hasCSS("box-shadow", "none");
        // 아래 막대: 상자의 선과 같은 선 하나, 지금 있는 곳은 상자 제목과 같은 남색.
        assertThat(page.locator("#phone-bar")).hasCSS("border-top", "1px solid rgb(195, 204, 217)");
        assertThat(page.locator("#phone-bar [aria-current]")).hasCSS("color", "rgb(34, 52, 95)");
    }

    /**
     * 바닥글은 화면과 같은 바탕에 선도 없이 12px 글자 두 줄입니다: 접속자 수와 약관이 상자의 왼쪽 끝에 맞고, 개인정보처리방침만 굵습니다.
     * 선이 없는 대신 본문과 상자 사이(15px)보다 훨씬 넓게 떨어져 있습니다.
     */
    @Test
    void theFooterIsQuietAndStandsApart() {
        // 본문이 창보다 긴 쪽에서 봄(짧은 쪽의 바닥글은 창의 맨 아래에 있음).
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 300));
        page.navigate("/");
        var footer = page.locator("#site-footer");
        assertThat(footer).hasCSS("background-color", "rgb(245, 247, 250)");
        assertThat(footer).hasCSS("border-top-width", "0px");
        assertThat((String) footer.evaluate("""
                footer => {
                    const [visitors, ...links] = footer.querySelectorAll("#current-visitors, .footer-links a");
                    const box = part => part.getBoundingClientRect();
                    const left = part => Math.round(box(part).left - box(document.querySelector("#recent-posts")).left);
                    const sizes = new Set([visitors, ...links].map(word => getComputedStyle(word).fontSize));
                    const bold = links.filter(link => getComputedStyle(link).fontWeight > 400).map(link => link.getAttribute("href"));
                    const above = Math.round(box(footer.querySelector("p")).top - box(document.querySelector("#site-columns")).bottom);
                    return [[...sizes], left(visitors), left(links[0]), bold, box(links[0]).bottom - box(visitors).top < 50, above].join(" ");
                }""")).isEqualTo("12px 0 0 /legal/privacy true 56");
    }

    /** 먼저 있던 테마를 고르면 새 테마의 모양이 섞이지 않습니다: 띠 없이 보통 굵기인 상자 제목, 흰 바닥글과 회색 줄, 카드와 떨어진 바로가기. */
    @Test
    void theEarlierThemeKeepsItsOwnLook() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        page.evaluate("document.documentElement.dataset.theme = 'flowbite-2cpu'");
        screenshot("2cpu-earlier-theme");
        assertThat(strip("#recent-posts > :first-child")).contains(" rgba(0, 0, 0, 0) ").endsWith(" 400");
        assertThat(page.locator("#site-header")).hasCSS("border-bottom", "1px solid rgb(229, 231, 235)");
        assertThat(page.locator("#site-footer")).hasCSS("background-color", "rgb(255, 255, 255)");
        assertThat(page.locator("#site-footer")).hasCSS("border-top", "1px solid rgb(229, 231, 235)");
        assertThat(page.locator("#current-visitors")).hasCSS("font-size", "14px");
        assertThat(page.locator("#recent-posts")).hasCSS("border-radius", "7.5px");
        assertThat(gaps("#login-card", "#quick-icons", "#board-menu")).isEqualTo("15 15");
    }
}
