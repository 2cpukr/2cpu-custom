package com.javaboard.sites.twocpu;

import com.javaboard.domain.board.Article;
import com.javaboard.domain.board.Board;
import com.javaboard.domain.board.BoardAttachments;
import com.javaboard.domain.board.BoardEditor;
import com.javaboard.domain.board.BoardGroup;
import com.javaboard.domain.board.BoardSettings;
import com.javaboard.domain.board.BoardVoting;
import com.javaboard.domain.board.ContentFormat;
import com.javaboard.domain.board.DeletedCommentDisplay;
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
 * 2cpu 테마에서 누른 입력칸은 조용합니다: 글자를 쓰거나 고르는 칸은 굵기가 그대로인 옅은 대표 색 선 하나뿐이고(링도 바깥 선도
 * 없음, custom.css "누른 입력칸"), 버튼은 키보드로 갔을 때 대표 색 선이 또렷합니다. 아이디는 "browser-focus-"로 시작.
 */
@BrowserTest
class TwoCpuInputFocusBrowserTest extends BrowserTestSupport {

    private static final String MEMBER = "browser-focus-member";
    private static final String PASSWORD = "Br0wser!focus";
    private static final String BOARD = "/boards/focus_talk";
    /** 테마의 --brand-300. */
    private static final String PALE = "rgb(122, 155, 219)";
    private static final String ONE_PALE_LINE = "1px " + PALE;
    /** 지금 보이는 선: 테두리, 링(그림자), 바깥 선. */
    private static final String LINES = """
            box => {
                const look = getComputedStyle(box);
                return [
                    look.borderTopWidth === "0px" ? "" : `${look.borderTopWidth} ${look.borderTopColor}`,
                    look.boxShadow === "none" ? "" : `ring ${look.boxShadow}`,
                    look.outlineStyle === "none" || look.outlineColor === "rgba(0, 0, 0, 0)" ? ""
                        : `outline ${look.outlineWidth} ${look.outlineColor}`,
                ].filter(line => line).join(", ");
            }""";

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private EntityManager entityManager;

    private String post;

    @BeforeAll
    void seed() {
        var member = members().member(MEMBER, PASSWORD, "초점회원");
        post = transactions.execute(status -> {
            var group = new BoardGroup("focus_group", "초점 그룹", 0, true);
            entityManager.persist(group);
            for (var permission : List.of(AclPermission.LIST, AclPermission.READ, AclPermission.WRITE, AclPermission.COMMENT)) {
                entityManager.persist(AclPolicy.allow("BOARD_GROUP", String.valueOf(group.getId()), permission,
                        AclSubjectType.LEVEL, "2"));
            }
            var board = new Board(group, "focus_talk", new BoardSettings("초점 게시판", null, 15,
                    DeletedCommentDisplay.SHOW_TEXT, 0, true, BoardVoting.OFF, false, false, BoardAttachments.OFF,
                    new BoardEditor(ContentFormat.RICH, 5120)));
            entityManager.persist(board);
            var article = Article.post(board, member, "댓글을 쓸 글", "본문입니다.", false);
            entityManager.persist(article);
            article.startThread();
            return BOARD + "/" + article.getId();
        });
    }

    @Test
    void aPressedBoxHasOnePaleLine() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        page.navigate("/login");
        press("#username");
        expectOnePaleLine("#username");

        signInAs(MEMBER, PASSWORD);
        page.navigate(BOARD);
        page.locator(".search-open").click();
        press("#search-query");
        expectOnePaleLine("#search-fold > .border");
        assertThat(lines("#search-query")).isEmpty();

        page.navigate(BOARD + "/write");
        // 글쓰기 화면은 상자가 하나라 칸에는 테두리가 없고, 쓰는 칸 아래의 선만 옅은 대표 색입니다.
        press("#title");
        assertThat(lines("#title")).isEmpty();
        assertThat(page.locator(".title-row")).hasCSS("border-bottom-color", PALE);
        press(".ProseMirror");
        assertThat(lines(".rich-editor")).isEmpty();
        assertThat(lines(".ProseMirror")).isEmpty();
        assertThat(page.locator(".post-foot")).hasCSS("border-top-color", PALE);

        page.navigate("/messages/write");
        press("#recipient-input");
        expectOnePaleLine("#recipient-box");
        assertThat(lines("#recipient-input")).isEmpty();

        page.navigate(post);
        var comment = "#comment-form textarea";
        press(comment);
        expectOnePaleLine(".comment-box:has(> #comment-form-content)");
        // 너무 짧아 거절된 칸도 바탕만 분홍이고 선은 같습니다.
        page.keyboard().type("네");
        page.locator("#comment-form button[type=submit]").click();
        assertThat(page.locator(comment)).hasAttribute("aria-invalid", "true");
        press(comment);
        expectOnePaleLine(".comment-box:has(> #comment-form-content)");
        screenshot("2cpu-pressed-comment-box");
    }

    @Test
    void aButtonReachedWithTheKeyboardKeepsItsClearLine() {
        openPage(new Browser.NewContextOptions().setViewportSize(1280, 800));
        signInAs(MEMBER, PASSWORD);
        page.navigate(BOARD + "/write");
        page.keyboard().press("Tab");
        var cancel = "#content a.rounded-lg.border[href='" + BOARD + "']";
        page.locator(cancel).focus();
        assertThat(lines(cancel)).endsWith("outline 2px rgb(36, 89, 184)");
    }

    private void press(String box) {
        page.locator(box).click();
    }

    private void expectOnePaleLine(String box) {
        assertThat(lines(box)).as(page.url() + " " + box).isEqualTo(ONE_PALE_LINE);
    }

    private String lines(String box) {
        return (String) page.locator(box).evaluate(LINES);
    }
}
