package com.javaboard.sites.twocpu.legacy;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 게시판 글({@code g4_write_<bo_table>}) → {@code articles}, {@code article_comments}.
 * <ul>
 *   <li>게시판은 만들지 않습니다(설정·권한은 관리자가 손으로, 사용자 결정). 옛 {@code bo_table}과 같은 코드(또는
 *       {@code twocpu.legacy-import.boards}에 적은 코드)의 게시판이 있어야 옮기고, 없으면 건너뛰고 안내합니다.</li>
 *   <li>글 순서: 오래된 스레드부터 넣어 새 번호가 커지므로 javaboard 목록도 옛 목록 순서와 같습니다. 답글 위치는
 *       {@link LegacyReplyPath}. 공지({@code bo_notice}), 비밀글({@code wr_option} secret), 조회·추천·비추천 수, 쓴 시각을
 *       옮기고, 말머리({@code ca_name})는 제목 앞 {@code [말머리]}로 붙입니다(javaboard에 말머리 없음).</li>
 *   <li>본문은 이 단계에서 텍스트 글로 옮깁니다({@link LegacyText}).</li>
 *   <li>댓글: 옛 댓글의 답글({@code wr_comment_reply})은 javaboard처럼 한 단계로, 그 댓글 묶음의 첫 댓글 아래에 둡니다.</li>
 *   <li>비회원이 쓴 글·댓글({@code mb_id} 없음)은 옮기지 않습니다(사용자 결정: 비회원 글은 포기). 비회원 글에 달린 답글·
 *       댓글도 원글이 없어 함께 빠집니다.</li>
 * </ul>
 */
@LegacyImportComponent
public class ArticleImportStep implements LegacyImportStep {

    private static final List<String> COLUMNS = List.of("wr_id", "wr_num", "wr_reply", "wr_parent", "wr_is_comment",
            "wr_comment", "wr_comment_reply", "ca_name", "wr_option", "wr_subject", "wr_content", "wr_hit", "wr_good",
            "wr_nogood", "mb_id", "wr_datetime", "wr_last");
    private static final int TITLE_MAX = 200;

    @Override
    public int order() {
        return 200;
    }

    @Override
    public void report(LegacyImportContext context) {
        for (var board : boards(context)) {
            var write = context.source().writeTable(board.boTable());
            if (!context.source().exists(write)) {
                context.report().note("게시판 " + board.boTable() + "의 글 표 " + write + "가 없습니다.");
                continue;
            }
            long posts = context.source().count("select count(*) from " + write + " where wr_is_comment = 0");
            long comments = context.source().count("select count(*) from " + write + " where wr_is_comment = 1");
            var code = targetCode(context, board.boTable());
            boolean ready = boardId(context, code) != null;
            context.report().add(ready ? "옮길 글" : "옮기지 못할 글(게시판 없음)", posts);
            context.report().add(ready ? "옮길 댓글" : "옮기지 못할 댓글(게시판 없음)", comments);
            context.report().note("게시판 " + board.boTable() + " \"" + board.subject() + "\" → " + code
                    + (ready ? "" : " (새 게시판이 없음: 관리자 화면에서 이 코드로 먼저 만드세요)")
                    + ", 글 " + posts + ", 댓글 " + comments);
        }
    }

    @Override
    public void run(LegacyImportContext context) {
        for (var board : boards(context)) {
            var write = context.source().writeTable(board.boTable());
            var code = targetCode(context, board.boTable());
            Long boardId = boardId(context, code);
            if (!context.source().exists(write)) {
                continue;
            }
            if (boardId == null) {
                context.report().note("게시판 " + board.boTable() + "는 새 게시판 " + code + "가 없어 옮기지 않았습니다.");
                continue;
            }
            if (!context.ids().has(LegacyKind.BOARD, board.boTable())) {
                context.transactions().executeWithoutResult(
                        status -> context.ids().remember(LegacyKind.BOARD, board.boTable(), boardId));
            }
            posts(context, board, write, boardId);
            comments(context, board, write, boardId);
            context.transactions().executeWithoutResult(status -> context.target().update("""
                    update articles set comment_count = (select count(*) from article_comments c
                        where c.article_id = articles.id and c.is_deleted = false)
                    where board_id = ?""", boardId));
        }
    }

    private void posts(LegacyImportContext context, LegacyBoard board, String write, long boardId) {
        var source = context.source();
        var columns = source.columns(write);
        var select = String.join(", ", source.present(write, COLUMNS));
        Map<Long, Long> threadOf = new HashMap<>();
        source.each("select " + select + " from " + write + " where wr_is_comment = 0 order by wr_num desc, wr_reply asc",
                rows -> {
                    var row = new LegacyRow(rows, columns);
                    try {
                        long wrId = row.number("wr_id");
                        long wrNum = row.number("wr_num");
                        var key = LegacyKind.post(board.boTable(), wrId);
                        var existing = context.ids().find(LegacyKind.ARTICLE, key);
                        boolean first = row.text("wr_reply").isEmpty();
                        if (existing.isPresent()) {
                            if (first) {
                                threadOf.put(wrNum, context.target().queryForObject(
                                        "select thread_no from articles where id = ?", Long.class, existing.get()));
                            }
                            return;
                        }
                        if (row.text("mb_id").isBlank()) {
                            context.report().add("비회원 글 건너뜀", 1);
                            return;
                        }
                        Long thread = first ? null : threadOf.get(wrNum);
                        if (!first && thread == null) {
                            context.report().add("글 건너뜀(원글 없는 답글)", 1);
                            return;
                        }
                        long id = savePost(context, board, boardId, row, key, thread);
                        if (first) {
                            threadOf.put(wrNum, -id);
                        }
                    } catch (SQLException | RuntimeException failed) {
                        context.ids().forget();
                        context.report().add("글 실패", 1);
                        context.report().note("게시판 " + board.boTable() + " 글 하나를 옮기지 못했습니다: " + failed.getMessage());
                    }
                });
    }

    private long savePost(LegacyImportContext context, LegacyBoard board, long boardId, LegacyRow row, String key,
                          Long thread) throws SQLException {
        var options = Set.of(row.text("wr_option").toLowerCase(Locale.ROOT).split(","));
        boolean html = options.contains("html1") || options.contains("html2");
        var category = LegacyText.line(row.text("ca_name"));
        var title = (category.isEmpty() ? "" : "[" + category + "] ") + LegacyText.line(row.text("wr_subject"));
        title = title.isBlank() ? "(제목 없음)" : title.length() > TITLE_MAX ? title.substring(0, TITLE_MAX) : title;
        var content = LegacyText.of(row.text("wr_content"), html);
        var created = written(context, row);
        var updated = context.clock().dateTime(row.text("wr_last"));
        var author = author(context, row);
        long wrId = row.number("wr_id");
        var post = new Post(title, content, LegacyReplyPath.of(row.text("wr_reply")),
                thread == null && board.notices().contains(wrId), options.contains("secret"), (int) row.number("wr_hit"),
                (int) row.number("wr_good"), (int) row.number("wr_nogood"), created,
                updated != null && updated.isAfter(created) ? updated : created);
        return context.transactions().execute(status -> {
            var target = context.target();
            long id = LegacyWrites.insert(target, """
                    insert into articles (board_id, author_id, thread_no, reply_path, is_notice, is_secret, title, content,
                        content_format, view_count, recommend_count, disrecommend_count, comment_count, created_at, updated_at)
                    values (?, ?, ?, ?, ?, ?, ?, ?, 'TEXT', ?, ?, ?, 0, ?, ?)""",
                    boardId, author, thread == null ? 0L : thread, post.replyPath(), post.notice(), post.secret(),
                    post.title(), post.content(), post.views(), post.recommends(), post.disrecommends(), post.created(),
                    post.updated());
            if (thread == null) {
                target.update("update articles set thread_no = ? where id = ? and board_id = ?", -id, id, boardId);
            }
            context.ids().remember(LegacyKind.ARTICLE, key, id);
            return id;
        });
    }

    private void comments(LegacyImportContext context, LegacyBoard board, String write, long boardId) {
        var source = context.source();
        var columns = source.columns(write);
        var select = String.join(", ", source.present(write, COLUMNS));
        Map<String, Long> groupHead = new HashMap<>();
        source.each("select " + select + " from " + write
                + " where wr_is_comment = 1 order by wr_parent, wr_comment, wr_comment_reply, wr_id", rows -> {
            var row = new LegacyRow(rows, columns);
            try {
                long wrId = row.number("wr_id");
                var key = LegacyKind.post(board.boTable(), wrId);
                var group = row.number("wr_parent") + "/" + row.number("wr_comment");
                boolean head = row.text("wr_comment_reply").isEmpty();
                var existing = context.ids().find(LegacyKind.COMMENT, key);
                if (existing.isPresent()) {
                    if (head) {
                        groupHead.put(group, existing.get());
                    }
                    return;
                }
                if (row.text("mb_id").isBlank()) {
                    context.report().add("비회원 댓글 건너뜀", 1);
                    return;
                }
                var articleId = context.ids().find(LegacyKind.ARTICLE, LegacyKind.post(board.boTable(), row.number("wr_parent")));
                if (articleId.isEmpty()) {
                    context.report().add("댓글 건너뜀(글 없음)", 1);
                    return;
                }
                var parent = head ? null : groupHead.get(group);
                var options = Set.of(row.text("wr_option").toLowerCase(Locale.ROOT).split(","));
                var content = LegacyText.of(row.text("wr_content"), options.contains("html1") || options.contains("html2"));
                var created = written(context, row);
                var author = author(context, row);
                long id = context.transactions().execute(status -> {
                    long saved = LegacyWrites.insert(context.target(), """
                            insert into article_comments (article_id, board_id, parent_id, author_id, content, is_secret,
                                is_deleted, created_at, updated_at)
                            values (?, ?, ?, ?, ?, ?, false, ?, ?)""",
                            articleId.get(), boardId, parent, author, content, options.contains("secret"), created, created);
                    context.ids().remember(LegacyKind.COMMENT, key, saved);
                    return saved;
                });
                if (head || parent == null) {
                    groupHead.putIfAbsent(group, id);
                }
                context.report().add("댓글", 1);
            } catch (SQLException | RuntimeException failed) {
                context.ids().forget();
                context.report().add("댓글 실패", 1);
                context.report().note("게시판 " + board.boTable() + " 댓글 하나를 옮기지 못했습니다: " + failed.getMessage());
            }
        });
    }

    private static LocalDateTime written(LegacyImportContext context, LegacyRow row) throws SQLException {
        var at = context.clock().dateTime(row.text("wr_datetime"));
        return at != null ? at : LocalDateTime.of(2000, 1, 1, 0, 0);
    }

    private static Long author(LegacyImportContext context, LegacyRow row) throws SQLException {
        var mbId = row.text("mb_id").trim();
        var id = context.ids().find(LegacyKind.MEMBER, mbId);
        if (id.isEmpty()) {
            context.report().add("글쓴이를 못 찾은 글·댓글", 1);
        }
        return id.orElse(null);
    }

    private List<LegacyBoard> boards(LegacyImportContext context) {
        var table = context.source().table("board");
        if (!context.source().exists(table)) {
            context.report().note(table + " 표가 없습니다.");
            return List.of();
        }
        var columns = context.source().columns(table);
        var select = String.join(", ", context.source().present(table, List.of("bo_table", "bo_subject", "bo_notice")));
        var boards = new java.util.ArrayList<LegacyBoard>();
        context.source().each("select " + select + " from " + table + " order by bo_table", rows -> {
            var row = new LegacyRow(rows, columns);
            var notices = new HashSet<Long>();
            for (var id : row.text("bo_notice").split("\\s+")) {
                if (id.matches("\\d+")) {
                    notices.add(Long.parseLong(id));
                }
            }
            boards.add(new LegacyBoard(row.text("bo_table"), LegacyText.line(row.text("bo_subject")), notices));
        });
        return boards;
    }

    private static String targetCode(LegacyImportContext context, String boTable) {
        return context.properties().boards().getOrDefault(boTable, boTable.toLowerCase(Locale.ROOT));
    }

    private static Long boardId(LegacyImportContext context, String code) {
        var ids = context.target().queryForList("select id from boards where code = ?", Long.class, code);
        return ids.isEmpty() ? null : ids.getFirst();
    }

    private record Post(String title, String content, String replyPath, boolean notice, boolean secret, int views,
                        int recommends, int disrecommends, LocalDateTime created, LocalDateTime updated) {
    }

    private record LegacyBoard(String boTable, String subject, Set<Long> notices) {
    }
}
