package com.javaboard.sites.twocpu.legacy;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;

/**
 * 옮긴 글·댓글의 글쓴이. 회원을 못 옮긴 채(아이디가 이미 있음, 실패) 들어간 글은 글쓴이가 비어 있는데, 회원 문제를 고치고
 * 다시 돌리면 그 빈 글쓴이만 채웁니다. 글쓴이가 있는 글은 건드리지 않습니다.
 */
final class LegacyAuthors {

    private static final String MISSING = "글쓴이를 못 찾은 글·댓글";

    private final LegacyImportContext context;
    /** {@code articles} 또는 {@code article_comments}. */
    private final String table;
    private final long boardId;
    /** 앞서 옮긴 것 가운데 글쓴이가 빈 행(한 번에 읽어 두어, 다시 돌릴 때 행마다 묻지 않음). */
    private final Set<Long> empty;

    LegacyAuthors(LegacyImportContext context, String table, long boardId) {
        this.context = context;
        this.table = table;
        this.boardId = boardId;
        this.empty = new HashSet<>(context.target().queryForList(
                "select id from " + table + " where board_id = ? and author_id is null", Long.class, boardId));
    }

    /** 옛 글을 쓴 회원의 새 번호. 옮기지 못한 회원이면 null이고 결과에 셉니다. */
    Long of(LegacyRow row) throws SQLException {
        var id = context.ids().find(LegacyKind.MEMBER, row.text("mb_id").trim());
        if (id.isEmpty()) {
            context.report().add(MISSING, 1);
        }
        return id.orElse(null);
    }

    /** 이미 옮긴 행의 글쓴이가 비어 있으면 채웁니다(그사이 완전 삭제된 회원이면 그대로 둠). */
    void fill(long id, LegacyRow row) throws SQLException {
        if (!empty.contains(id)) {
            return;
        }
        var author = of(row);
        if (author == null) {
            return;
        }
        int filled = context.target().update("update " + table + " set author_id = ? where id = ? and board_id = ? "
                + "and author_id is null and exists (select 1 from users where id = ? and purged_at is null)",
                author, id, boardId, author);
        if (filled > 0) {
            context.report().add("글쓴이를 채운 글·댓글", filled);
        }
    }
}
