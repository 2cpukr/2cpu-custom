package com.javaboard.sites.twocpu.legacy;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.domain.board.Board;
import com.javaboard.domain.board.BoardAttachments;
import com.javaboard.domain.board.BoardEditor;
import com.javaboard.domain.board.BoardGroup;
import com.javaboard.domain.board.BoardSettings;
import com.javaboard.domain.board.BoardVoting;
import com.javaboard.domain.board.DeletedCommentDisplay;
import com.javaboard.domain.board.ImagePosition;
import com.javaboard.domain.board.NewMark;
import com.javaboard.domain.member.User;
import com.javaboard.dto.board.PostLinks;
import com.javaboard.repository.board.BoardGroupRepository;
import com.javaboard.repository.board.BoardRepository;
import com.javaboard.repository.member.UserRepository;
import com.javaboard.security.password.MysqlPasswordHash;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.support.WebIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 변환기: 옛 2cpu.co.kr(그누보드4) 표(테스트는 H2 MySQL 모드)를 읽어 회원·글·댓글을 옮기고, 다시 돌려도 겹치지 않고,
 * 옛 글 주소가 새 글로 넘어가고, 옛 MySQL 해시 회원이 옛 비밀번호로 로그인되는지.
 */
@TestPropertySource(properties = {
        "twocpu.legacy-import.enabled=true",
        "twocpu.legacy-import.mode=report",
        "twocpu.legacy-import.exit-when-done=false",
        "twocpu.legacy-import.url=" + LegacyImportWebTest.SOURCE,
        "twocpu.legacy-import.username=sa",
        "twocpu.legacy-import.password="
})
class LegacyImportWebTest extends WebIntegrationTest {

    static final String SOURCE = "jdbc:h2:mem:legacy-g4;MODE=MySQL;DB_CLOSE_DELAY=-1;"
            + "INIT=RUNSCRIPT FROM 'classpath:legacy/g4-schema.sql'";

    @Autowired
    private MovedMembers moved;
    @Autowired
    private LegacyImporter importer;
    @Autowired
    private UserRepository users;
    @Autowired
    private BoardGroupRepository groups;
    @Autowired
    private BoardRepository boards;
    @Autowired
    private MysqlPasswordHash mysql;

    @Autowired
    private List<LegacyImportStep> steps;
    @Autowired
    private LegacySource source;
    @Autowired
    private LegacyIds ids;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private StorageTimeZone storageTimeZone;
    @Autowired
    private LegacyImportProperties properties;
    @Autowired
    private AuditRecorder audit;

    private JdbcTemplate old;

    @BeforeEach
    void oldSite() {
        old = new JdbcTemplate(new DriverManagerDataSource(SOURCE, "sa", ""));
        if (users.findByUsername("legacy-taken").isPresent()) {
            return;
        }
        users.save(new User("legacy-taken", null));
        var group = groups.save(new BoardGroup("legacy_group", "옛 게시판", 0, true));
        boards.save(new Board(group, "free", new BoardSettings("자유게시판", null, 15, DeletedCommentDisplay.SHOW_TEXT, 0,
                true, BoardVoting.OFF, false, false, new BoardAttachments(false, 0, 100, "", false, ImagePosition.TOP,
                800, false), BoardEditor.TEXT, NewMark.DEFAULT, "basic", "basic")));

        var bcrypt = new BCryptPasswordEncoder().encode("alice-pass1").replaceFirst("^\\$2a\\$", "\\$2y\\$");
        member("alice1", bcrypt, "앨리스", "alice@example.com", 3, 1500, "", "<b>안녕</b>하세요", 1);
        member("bobby1", mysql.hash("bobby-pass1"), "앨리스", "ALICE@example.com", 2, 10, "", "", 0);
        member("carol1", mysql.hash("carol-pass1"), "캐럴", "carol@example.com", 2, 0, "20200101", "자기소개", 1);
        member("legacy-taken", bcrypt, "먼저있던", "taken@example.com", 2, 0, "", "", 0);
        old.update("insert into g4_board (bo_table, bo_subject, bo_notice) values ('free', '자유게시판', '3\n'), "
                + "('gone', '없는 게시판', '')");
        // 1: 글(말머리, HTML), 2: 1의 답글, 3: 비밀 공지, 4: 비회원 글, 5·6: 1의 댓글과 그 답글, 7: 비회원 글의 댓글
        post(1, -1, "", "alice1", "질문", "html1", "첫 글",
                "<p>줄1</p><p>줄2 <a href=\"https://example.com/x\">링크</a></p><script>x()</script>", 10, 2);
        post(2, -1, "A", "bobby1", "", "", "Re: 첫 글", "답글 본문", 3, 0);
        post(3, -2, "", "alice1", "", "secret", "공지", "공지 본문 &amp; 끝", 0, 0);
        post(4, -3, "", "", "", "", "비회원 글", "손님", 0, 0);
        comment(5, 1, 1, "", "bobby1", "댓글");
        comment(6, 1, 1, "A", "alice1", "댓글의 답글");
        comment(7, 4, 1, "", "alice1", "비회원 글의 댓글");
        old.update("insert into g4_write_gone (wr_num, mb_id) values (-1, 'alice1')");
    }

    @Test
    void membersPostsAndCommentsMoveOnceAndOldAddressesLeadToThem() throws Exception {
        var first = importer.importAll();
        assertThat(first.count(MemberImportStep.ITEM)).isEqualTo(3);
        assertThat(first.count("댓글")).isEqualTo(2);
        assertThat(first.notes()).anyMatch(note -> note.contains("legacy-taken"))
                .anyMatch(note -> note.contains("gone"));

        // 회원: bcrypt는 그대로, 옛 MySQL 해시는 감싸서, 탈퇴 회원은 비밀번호·이메일 없이. 겹친 닉네임·이메일.
        assertThat(hash("alice1")).startsWith("$2y$");
        assertThat(hash("bobby1")).startsWith("{mysql}$2");
        assertThat(hash("carol1")).isNull();
        assertThat(column("select status from users where username = 'carol1'")).isEqualTo("WITHDRAWN");
        assertThat(column("select p.nickname from user_profiles p join users u on u.id = p.user_id where u.username = 'bobby1'"))
                .isEqualTo("앨리스_2");
        assertThat(column("select p.email from user_profiles p join users u on u.id = p.user_id where u.username = 'bobby1'"))
                .isNull();
        assertThat(column("select b.content from member_bios b join users u on u.id = b.user_id where u.username = 'alice1'"))
                .isEqualTo("안녕하세요");
        assertThat(jdbcTemplate.queryForObject("select points from users where username = 'alice1'", Long.class))
                .isEqualTo(1500L);

        // 오래 안 온 회원 정리는 옮긴 날부터 셉니다.
        long alice = jdbcTemplate.queryForObject("select id from users where username = 'alice1'", Long.class);
        assertThat(moved.kept(List.of(alice, -1L), Instant.now().minus(Duration.ofDays(365)))).containsExactly(alice);
        assertThat(moved.kept(List.of(alice), Instant.now().plus(Duration.ofDays(1)))).as("옮긴 지 그만큼 지남").isEmpty();

        // 글: 비회원 글은 빠지고, 옛 목록 순서(오래된 스레드가 뒤), 답글 위치, 공지·비밀, 말머리, 본문 글자.
        long boardId = boards.findByCode("free").orElseThrow().getId();
        var rows = jdbcTemplate.queryForList("""
                select title, reply_path, is_notice, is_secret, content, view_count, recommend_count, comment_count, created_at
                from articles where board_id = ? order by thread_no, reply_path""", boardId);
        assertThat(rows).extracting(row -> row.get("title")).containsExactly("공지", "[질문] 첫 글", "Re: 첫 글");
        assertThat(rows.get(0)).containsEntry("is_notice", true).containsEntry("is_secret", true)
                .containsEntry("content", "공지 본문 & 끝");
        assertThat(rows.get(1)).containsEntry("reply_path", "").containsEntry("view_count", 10)
                .containsEntry("recommend_count", 2).containsEntry("comment_count", 2)
                .containsEntry("content", "줄1\n\n줄2 링크 (https://example.com/x)");
        assertThat(((java.sql.Timestamp) rows.get(1).get("created_at")).toLocalDateTime())
                .isEqualTo(LocalDateTime.of(2010, 6, 1, 10, 0));
        assertThat(rows.get(2)).containsEntry("reply_path", "00");
        var comments = jdbcTemplate.queryForList(
                "select id, parent_id, content from article_comments where board_id = ? order by id", boardId);
        assertThat(comments).hasSize(2);
        assertThat(comments.get(1)).containsEntry("parent_id", comments.get(0).get("id"))
                .containsEntry("content", "댓글의 답글");

        // 다시 돌리면 아무것도 더하지 않음
        var again = importer.importAll();
        assertThat(again.count(MemberImportStep.ITEM)).isZero();
        assertThat(jdbcTemplate.queryForObject("select count(*) from articles where board_id = ?", Long.class, boardId))
                .isEqualTo(3L);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from admin_audit_logs where action = 'TWOCPU_LEGACY_IMPORT'", Long.class)).isEqualTo(2L);

        // 옛 주소
        long article = jdbcTemplate.queryForObject("select id from articles where board_id = ? and title = '[질문] 첫 글'",
                Long.class, boardId);
        assertThat(oldAddress("/bbs/board.php?bo_table=free&wr_id=1")).isEqualTo("/boards/free/" + article);
        assertThat(oldAddress("/bbs/board.php?bo_table=free&wr_id=5"))
                .isEqualTo(PostLinks.comment("free", article, ((Number) comments.get(0).get("id")).longValue()));
        assertThat(oldAddress("/bbs/board.php?bo_table=free")).isEqualTo("/boards/free");
        // 옮기지 않은 글은 목록으로 넘기지 않고 404(검색엔진이 지운 글로 봄).
        assertThat(send(htmlRequest("/bbs/board.php?bo_table=free&wr_id=4")).statusCode()).isEqualTo(404);
        assertThat(send(htmlRequest("/bbs/board.php?bo_table=gone&wr_id=1")).statusCode()).isEqualTo(404);

        // 옛 MySQL 해시 회원은 옛 비밀번호로 로그인되고 그 뒤로 bcrypt
        loginMember(browser(), "bobby1", "bobby-pass1");
        assertThat(hash("bobby1")).startsWith("$2");

        postsOfAMemberAlreadyThereGetTheirAuthorOnceSaid(boardId);
    }

    /** 아이디가 이미 있어 건너뛴 회원의 글: 글쓴이 없이 들어가고, 본인이라고 적어 다시 돌리면 채워짐(계정은 그대로). */
    private void postsOfAMemberAlreadyThereGetTheirAuthorOnceSaid(long boardId) {
        assertThat(importer.report().notes()).anyMatch(note -> note.contains("legacy-taken") && note.contains("members"));
        post(8, -4, "", "legacy-taken", "", "", "먼저 있던 회원의 글", "본문", 0, 0);
        comment(9, 8, 1, "", "legacy-taken", "먼저 있던 회원의 댓글");
        assertThat(importer.importAll().count("글쓴이를 못 찾은 글·댓글")).isEqualTo(2);
        assertThat(authors(boardId)).containsExactly(null, null);
        assertThat(importer.importAll().count("글쓴이를 못 찾은 글·댓글")).as("다시 돌려도 그대로면 다시 알림").isEqualTo(2);

        assertThat(importerWith(Map.of("legacy-taken", "legacy-nobody")).importAll().notes())
                .anyMatch(note -> note.contains("legacy-nobody"));
        assertThat(authors(boardId)).containsExactly(null, null);

        long others = othersWithAuthor(boardId);
        var linked = importerWith(Map.of("legacy-taken", "legacy-taken")).importAll();
        long taken = users.findByUsername("legacy-taken").orElseThrow().getId();
        assertThat(linked.count("글쓴이를 채운 글·댓글")).isEqualTo(2);
        assertThat(authors(boardId)).containsExactly(taken, taken);
        assertThat(othersWithAuthor(boardId)).isEqualTo(others);
        assertThat(jdbcTemplate.queryForMap("select password_hash, points from users where id = ?", taken))
                .containsEntry("password_hash", null).containsEntry("points", 0L);
        assertThat(importer.importAll().count("글쓴이를 채운 글·댓글")).isZero();
    }

    /** 먼저 있던 회원의 글과 댓글의 글쓴이. */
    private List<Long> authors(long boardId) {
        return jdbcTemplate.queryForList("""
                select author_id from articles where board_id = ? and title = '먼저 있던 회원의 글'
                union all select author_id from article_comments where board_id = ? and content = '먼저 있던 회원의 댓글'""",
                Long.class, boardId, boardId);
    }

    private long othersWithAuthor(long boardId) {
        return jdbcTemplate.queryForObject("""
                select count(*) from articles a join users u on u.id = a.author_id
                where a.board_id = ? and u.username in ('alice1', 'bobby1')""", Long.class, boardId);
    }

    private LegacyImporter importerWith(Map<String, String> members) {
        var with = new LegacyImportProperties(true, "import", false, properties.url(), properties.username(),
                properties.password(), properties.tablePrefix(), properties.timeZone(), properties.boards(), members);
        return new LegacyImporter(steps, source, ids, jdbcTemplate, transactionManager, storageTimeZone, with, audit);
    }

    @Test
    void namesWithAnUnderscoreAreReadFromYamlInBrackets() {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ByteArrayResource("""
                twocpu.legacy-import:
                  members:
                    "[old_Id]": new_id
                    plain1: other
                """.getBytes(StandardCharsets.UTF_8)));
        var read = new Binder(new MapConfigurationPropertySource(yaml.getObject()))
                .bind("twocpu.legacy-import", LegacyImportProperties.class).get();
        assertThat(read.members()).containsOnly(Map.entry("old_Id", "new_id"), Map.entry("plain1", "other"));
    }

    private String oldAddress(String path) throws Exception {
        HttpResponse<String> response = send(htmlRequest(path));
        assertThat(response.statusCode()).isEqualTo(301);
        return response.headers().firstValue("Location").orElseThrow();
    }

    private String hash(String username) {
        return column("select password_hash from users where username = '" + username + "'");
    }

    private String column(String sql) {
        return jdbcTemplate.queryForObject(sql, String.class);
    }

    private void member(String id, String password, String nick, String email, int level, int point, String leave,
                        String profile, int open) {
        old.update("""
                insert into g4_member (mb_id, mb_password, mb_name, mb_nick, mb_email, mb_level, mb_point, mb_datetime,
                    mb_today_login, mb_leave_date, mb_signature, mb_profile, mb_open, mb_hp)
                values (?, ?, '실명', ?, ?, ?, ?, '2010-05-01 12:00:00', '2020-02-02 02:02:02', ?, '', ?, ?, '010-0000-0000')""",
                id, password, nick, email, level, point, leave, profile, open);
    }

    private void post(int id, int num, String reply, String mbId, String category, String option, String subject,
                      String content, int hit, int good) {
        old.update("""
                insert into g4_write_free (wr_id, wr_num, wr_reply, wr_parent, wr_is_comment, ca_name, wr_option, wr_subject,
                    wr_content, wr_hit, wr_good, mb_id, wr_name, wr_datetime)
                values (?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?, '이름', ?)""",
                id, num, reply, id, category, option, subject, content, hit, good, mbId,
                "2010-06-0" + id + " 10:00:00");
    }

    private void comment(int id, int parent, int group, String reply, String mbId, String content) {
        old.update("""
                insert into g4_write_free (wr_id, wr_num, wr_parent, wr_is_comment, wr_comment, wr_comment_reply,
                    wr_content, mb_id, wr_datetime)
                values (?, 0, ?, 1, ?, ?, ?, ?, '2010-07-01 10:00:00')""", id, parent, group, reply, content, mbId);
    }
}
