package com.javaboard.sites.twocpu.legacy;

/** {@code twocpu_legacy_ids.kind}: 옛 번호의 종류. */
public enum LegacyKind {
    /** 옛 {@code mb_id} → {@code users.id}. */
    MEMBER,
    /** 옛 {@code bo_table} → {@code boards.id}. */
    BOARD,
    /** 옛 {@code bo_table/wr_id}(글) → {@code articles.id}. */
    ARTICLE,
    /** 옛 {@code bo_table/wr_id}(댓글) → {@code article_comments.id}. */
    COMMENT;

    /** 글·댓글의 옛 번호: 게시판마다 따로 매긴 {@code wr_id}라 게시판 이름을 붙입니다. */
    public static String post(String boTable, long wrId) {
        return boTable + "/" + wrId;
    }
}
