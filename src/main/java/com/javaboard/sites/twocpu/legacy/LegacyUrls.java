package com.javaboard.sites.twocpu.legacy;

import com.javaboard.dto.board.PostLinks;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 옛 2cpu.co.kr 주소 → 새 주소. 옮긴 글은 글 화면, 댓글은 그 글의 댓글 자리, 게시판 주소(글 번호 없음)는 그 게시판 목록.
 * 옮기지 않은 글(비회원 글 등)·없는 글 번호와 옮기지 않은 게시판은 없음(404): 관계없는 목록으로 넘기면 검색엔진이
 * "없는 페이지"(soft 404)로 보므로(javaboard 설계 검토 21 R07).
 * 쿼리는 번호 표 한 번과 게시판 코드 한 번(글 화면이면 글·게시판을 함께).
 */
@Service
public class LegacyUrls {

    private static final Pattern BO_TABLE = Pattern.compile("[A-Za-z0-9_]{1,60}");

    private final LegacyIdRepository ids;
    private final JdbcTemplate jdbc;

    public LegacyUrls(LegacyIdRepository ids, JdbcTemplate jdbc) {
        this.ids = ids;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Optional<String> boardPage(String boTable, Long wrId) {
        if (boTable == null || !BO_TABLE.matcher(boTable).matches()) {
            return Optional.empty();
        }
        if (wrId != null) {
            var key = LegacyKind.post(boTable, wrId);
            var article = ids.findNewId(LegacyKind.ARTICLE, key);
            if (article.isPresent()) {
                return jdbc.query("select b.code, a.id from articles a join boards b on b.id = a.board_id where a.id = ?",
                        (rows, n) -> PostLinks.post(rows.getString(1), rows.getLong(2)), article.get()).stream().findFirst();
            }
            var comment = ids.findNewId(LegacyKind.COMMENT, key);
            if (comment.isPresent()) {
                return jdbc.query("""
                        select b.code, c.article_id from article_comments c join boards b on b.id = c.board_id
                        where c.id = ?""", (rows, n) -> PostLinks.comment(rows.getString(1), rows.getLong(2), comment.get()),
                        comment.get()).stream().findFirst();
            }
            return Optional.empty();
        }
        return ids.findNewId(LegacyKind.BOARD, boTable)
                .flatMap(boardId -> jdbc.queryForList("select code from boards where id = ?", String.class, boardId)
                        .stream().findFirst())
                .map(code -> "/boards/" + code);
    }
}
