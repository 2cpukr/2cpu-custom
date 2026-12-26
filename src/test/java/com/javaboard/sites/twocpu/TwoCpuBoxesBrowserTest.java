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
import com.javaboard.support.BrowserTest;
import com.javaboard.support.BrowserTestSupport;
import com.microsoft.playwright.Browser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 2cpu-custom-01 테마의 상자가 반듯합니다(custom.css): 상자마다 제목이 같은 높이의 옅은 띠에 있고, 최근 게시글의 글쓴이와 시각은 세로줄이
 * 맞고, 글 목록과 글 보기는 상자가 같은 자리에 있고, 글 목록의 줄이 낮고, 로그인과 바로가기가 한 상자입니다. 코어 화면의 클래스에 기대는
 * 모양이라 코어가 바뀌면 여기서 실패합니다. 먼저 있던 테마 flowbite-2cpu는 자기 모양 그대로입니다. 아이디는 "browser-box-", 게시판 코드는 "box_"로 시작.
 */
@BrowserTest
class TwoCpuBoxesBrowserTest extends BrowserTestSupport {

    private static final String PHONE = "Mozilla/5.0 (Linux; Android 15) Chrome/131.0 Mobile Safari/537.36";
    private static final String MEMBER = "browser-box-member";
    private static final String PASSWORD = "Br0wser!box";
    private static final String LIST = "/boards/box_one";

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private EntityManager entityManager;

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
        assertThat(strip("#comments-title")).as("comments").isEqualTo(strip);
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

    @Test
    void goingBetweenAListAndAPostMovesNeitherTheNameNorTheBox() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate(LIST);
        var list = place("#board-title a", ".board-list-paper");
        page.navigate(post);
        assertThat(place("#content > .board-name-link", "#content > article")).isEqualTo(list);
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

    @Test
    void theMenuHasTwoBoardsOnALineAndALongNameWhole() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        assertThat((String) page.locator("#board-menu").evaluate("""
                menu => {
                    const [one, two, long] = ["one", "two", "long"].map(code => menu.querySelector(`a[href="/boards/box_${code}"]`));
                    return `${one.offsetTop === two.offsetTop} ${long.offsetTop > one.offsetTop} ${long.scrollWidth <= long.clientWidth}`;
                }""")).isEqualTo("true true true");
    }

    /** 로그인 버튼이나 내 정보와 바로가기가 한 상자입니다. 휴대폰에서는 메뉴를 열었을 때만 보이고 빈 상자가 남지 않습니다. */
    @Test
    void signingInAndTheShortcutsShareOneBox() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/");
        assertThat(page.locator("#login-card > a")).isVisible();
        assertThat(joined("#login-card")).isEqualTo("0 0 0 0px 0px 0px");
        signInAs(MEMBER, PASSWORD);
        assertThat(joined("#profile-card")).isEqualTo("0 0 0 0px 0px 0px");
        context.close();

        openPage(new Browser.NewContextOptions().setViewportSize(390, 800).setUserAgent(PHONE));
        page.navigate("/");
        assertThat(page.locator("#quick-icons")).isHidden();
        openPhoneMenu();
        assertThat(page.locator("#quick-icons")).isVisible();
        // 방문자의 로그인 버튼은 머리글에 있으므로 바로가기만 온전한 상자로.
        assertThat(page.locator("#login-card")).isHidden();
        assertThat(page.locator("#quick-icons")).hasCSS("border-radius", "4px");
    }

    /** 카드와 그 아래 바로가기 줄이 맞닿은 곳: 사이의 틈, 왼쪽 끝과 오른쪽 끝의 차이, 카드의 아래 테두리와 맞닿은 두 모서리의 둥근 정도. */
    private String joined(String card) {
        return (String) page.evaluate("""
                card => {
                    const parts = [card, "#quick-icons"].map(part => document.querySelector(part));
                    const [above, below] = parts.map(part => part.getBoundingClientRect());
                    const [look, row] = parts.map(part => getComputedStyle(part));
                    return [below.top - above.bottom, below.left - above.left, below.right - above.right].map(Math.round)
                        .concat(look.borderBottomWidth, look.borderBottomLeftRadius, row.borderTopLeftRadius).join(" ");
                }""", card);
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
        assertThat(page.locator("#recent-posts")).hasCSS("border-radius", "7.5px");
        assertThat(joined("#login-card")).startsWith("15 0 ");
    }
}
