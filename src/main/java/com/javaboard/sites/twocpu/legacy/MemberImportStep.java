package com.javaboard.sites.twocpu.legacy;

import com.javaboard.domain.member.MemberPublicId;
import com.javaboard.domain.member.MemberStatus;
import com.javaboard.dto.common.NicknameLook;
import com.javaboard.security.password.MigratedPasswordEncoder;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 회원({@code g4_member}) → {@code users}, {@code user_profiles}, {@code member_bios}.
 * <ul>
 *   <li>아이디·닉네임·이메일·레벨·포인트 잔액·가입·마지막 로그인 시각·서명·자기소개만 옮깁니다. 이름·주민번호·주소·전화·생일·
 *       성별·비밀번호 질문·메모는 옮기지 않습니다(최소 수집).</li>
 *   <li>비밀번호: bcrypt({@code $2y$}/{@code $2a$})는 그대로 써서 같은 비밀번호로 로그인됩니다. 아주 오래된 회원의 옛 MySQL
 *       {@code PASSWORD()}·{@code OLD_PASSWORD()} 해시는 javaboard의 옮겨 온 비밀번호({@code {mysql}}+bcrypt(옛 해시))로
 *       저장해 옛 비밀번호로 로그인되고, 첫 로그인에 bcrypt로 바뀝니다(사용자 결정). 옛 해시 계산의 문자셋은
 *       custom/application.yml {@code javaboard.password.migrated-charset}(옛 사이트 EUC-KR).</li>
 *   <li>탈퇴 회원({@code mb_leave_date})은 글의 닉네임이 남도록 탈퇴 상태로만 옮기고(이메일·비밀번호·자기소개 없음),
 *       javaboard가 기간 뒤 가명으로 바꿉니다. 차단 회원({@code mb_intercept_date})은 차단 상태.</li>
 *   <li>아이디가 이미 있으면(먼저 만든 관리자 등) 다른 사람일 수 있어 건너뛰고 안내합니다. 본인이라고
 *       {@code twocpu.legacy-import.members}에 적었으면 그 계정에 잇기만 합니다(계정은 그대로). 겹친 닉네임은 뒤에 번호를 붙이고,
 *       겹친 이메일은 비웁니다.</li>
 * </ul>
 */
@LegacyImportComponent
public class MemberImportStep implements LegacyImportStep {

    static final String ITEM = "회원";
    private static final List<String> COLUMNS = List.of("mb_id", "mb_password", "mb_nick", "mb_nick_date", "mb_email",
            "mb_email_certify", "mb_level", "mb_point", "mb_datetime", "mb_today_login", "mb_leave_date",
            "mb_intercept_date", "mb_signature", "mb_profile", "mb_open");
    private static final String SAME_PERSON = "본인 계정이면 twocpu.legacy-import.members에 적으면 글을 그 계정에 잇습니다.";
    private static final int NICKNAME_MAX = 80;
    private static final int EMAIL_MAX = 120;
    private static final java.util.regex.Pattern MYSQL = java.util.regex.Pattern.compile("\\*[0-9A-Fa-f]{40}");
    private static final java.util.regex.Pattern MYSQL_OLD = java.util.regex.Pattern.compile("[0-9A-Fa-f]{16}");

    private final MigratedPasswordEncoder passwords;

    public MemberImportStep(MigratedPasswordEncoder passwords) {
        this.passwords = passwords;
    }

    @Override
    public int order() {
        return 100;
    }

    @Override
    public void report(LegacyImportContext context) {
        var table = context.source().table("member");
        if (!context.source().exists(table)) {
            context.report().note(table + " 표가 없습니다.");
            return;
        }
        context.report().add("옛 회원", context.source().count("select count(*) from " + table));
        var usernames = LegacyWrites.values(context.target(), "select username from users");
        context.source().each("select mb_id from " + table, rows -> {
            var id = rows.getString(1) == null ? "" : rows.getString(1).trim();
            if (usernames.contains(id) && !context.ids().has(LegacyKind.MEMBER, id)
                    && !context.properties().members().containsKey(id)) {
                context.report().add("새 DB에 이미 있는 아이디(글쓴이 없이 옮겨짐)", 1);
                context.report().note("아이디 " + id + "가 새 DB에 이미 있습니다. " + SAME_PERSON);
            }
        });
        if (context.source().columns(table).contains("mb_password")) {
            context.report().add("옛 MySQL 방식 비밀번호(첫 로그인에 bcrypt로 바뀜)", context.source().count(
                    "select count(*) from " + table + " where mb_password not like '$2%' and mb_password <> ''"));
        }
    }

    @Override
    public void run(LegacyImportContext context) {
        var source = context.source();
        var table = source.table("member");
        if (!source.exists(table)) {
            context.report().note(table + " 표가 없어 회원을 옮기지 않았습니다.");
            return;
        }
        var target = context.target();
        var taken = new Taken(
                LegacyWrites.values(target, "select username from users"),
                LegacyWrites.values(target, "select nickname from user_profiles"),
                LegacyWrites.values(target, "select nickname_key from user_profiles"),
                lower(LegacyWrites.values(target, "select email from user_profiles")));
        Integer highest = target.queryForObject("select max(level_no) from member_levels", Integer.class);
        int topLevel = highest == null ? 10 : highest;
        var columns = source.columns(table);
        var select = String.join(", ", source.present(table, COLUMNS));
        String order = columns.contains("mb_no") ? " order by mb_no" : "";
        source.each("select " + select + " from " + table + order, rows -> {
            var row = new LegacyRow(rows, columns);
            try {
                var member = read(row, context.clock(), topLevel);
                if (member.username().isBlank() || context.ids().has(LegacyKind.MEMBER, member.username())) {
                    return;
                }
                var same = context.properties().members().get(member.username());
                if (same != null) {
                    link(context, member.username(), same);
                    return;
                }
                if (taken.usernames().contains(member.username())) {
                    context.report().add("회원 건너뜀(아이디가 이미 있음)", 1);
                    context.report().note("아이디 " + member.username() + "가 새 DB에 이미 있어 옮기지 않았습니다. " + SAME_PERSON);
                    return;
                }
                save(context, member, taken);
            } catch (SQLException | RuntimeException failed) {
                context.ids().forget();
                context.report().add("회원 실패", 1);
                context.report().note("회원 한 명을 옮기지 못했습니다: " + failed.getMessage());
            }
        });
    }

    /** 옛 회원을 새 사이트에 이미 있는 본인 계정에 잇습니다. 그 아이디가 없으면 옮기지 않고 안내합니다. */
    private static void link(LegacyImportContext context, String oldId, String username) {
        var users = context.target().queryForList("select id from users where username = ? and purged_at is null",
                Long.class, username);
        if (users.isEmpty()) {
            context.report().add("회원 건너뜀(이을 아이디가 없음)", 1);
            context.report().note("옛 아이디 " + oldId + "를 이을 새 아이디 " + username + "가 없습니다(twocpu.legacy-import.members).");
            return;
        }
        context.transactions().executeWithoutResult(
                status -> context.ids().remember(LegacyKind.MEMBER, oldId, users.getFirst()));
        context.report().add("회원 이음(이미 있는 계정)", 1);
    }

    private Member read(LegacyRow row, LegacyClock clock, int topLevel) throws SQLException {
        var leftAt = clock.ymd(row.text("mb_leave_date"));
        var blockedAt = clock.ymd(row.text("mb_intercept_date"));
        var status = leftAt != null ? MemberStatus.WITHDRAWN : blockedAt != null ? MemberStatus.BLOCKED : MemberStatus.ACTIVE;
        var password = row.text("mb_password");
        var joined = clock.dateTime(row.text("mb_datetime"));
        int level = (int) Math.max(1, Math.min(topLevel, row.number("mb_level")));
        return new Member(row.text("mb_id").trim(), passwordHash(password),
                LegacyText.line(row.text("mb_nick")), clock.dateTime(row.text("mb_nick_date")),
                row.text("mb_email").trim().toLowerCase(Locale.ROOT), clock.dateTime(row.text("mb_email_certify")),
                level, row.number("mb_point"), joined, clock.dateTime(row.text("mb_today_login")), status, leftAt,
                LegacyText.of(row.text("mb_signature"), true), LegacyText.of(row.text("mb_profile"), true),
                row.number("mb_open") == 1);
    }

    /** 새 DB에 넣을 비밀번호 해시: bcrypt는 그대로, 옛 MySQL 해시는 감싸서, 모르는 모양은 없음(비밀번호 찾기로). */
    private String passwordHash(String old) {
        var hash = old.trim();
        if (hash.startsWith("$2")) {
            return hash;
        }
        if (MYSQL.matcher(hash).matches()) {
            return passwords.migrated("mysql", hash.toUpperCase(Locale.ROOT));
        }
        if (MYSQL_OLD.matcher(hash).matches()) {
            return passwords.migrated("mysql-old", hash.toLowerCase(Locale.ROOT));
        }
        return null;
    }

    private void save(LegacyImportContext context, Member member, Taken taken) {
        context.transactions().executeWithoutResult(status -> {
            var target = context.target();
            boolean left = member.status() == MemberStatus.WITHDRAWN;
            var created = member.joined() != null ? member.joined() : LocalDateTime.of(2000, 1, 1, 0, 0);
            long userId = LegacyWrites.insert(target, """
                    insert into users (username, public_id, password_hash, username_generated, member_level, points,
                        status, withdrawn_at, totp_enabled, failed_login_count, last_login_at, unread_notifications,
                        unread_messages, created_at, updated_at)
                    values (?, ?, ?, false, ?, ?, ?, ?, false, 0, ?, 0, 0, ?, ?)""",
                    member.username(), MemberPublicId.generate(), left ? null : member.passwordHash(), member.level(),
                    Math.max(0, member.points()), member.status().name(), member.leftAt(), member.lastLogin(), created,
                    created);
            var nickname = uniqueNickname(member, taken);
            var email = left || member.email().isEmpty() || member.email().length() > EMAIL_MAX
                    || taken.emails().contains(member.email()) ? null : member.email();
            if (email == null && !left && !member.email().isEmpty()) {
                context.report().add("이메일 비움(겹침·너무 김)", 1);
            }
            var bio = left ? "" : member.bio();
            var signature = left ? "" : member.signature();
            boolean bioShown = member.bioPublic() && !bio.isBlank();
            target.update("""
                    insert into user_profiles (user_id, nickname, nickname_key, nickname_changed_at, email, email_verified,
                        email_verified_at, bio_shown, signature_shown, mcp_hidden, links_told_only, created_at, updated_at)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, false, false, ?, ?)""",
                    userId, nickname, NicknameLook.key(nickname), member.nicknameChanged(), email,
                    email != null && member.emailVerified() != null, email == null ? null : member.emailVerified(),
                    bioShown, !signature.isBlank(), created, created);
            if (!bio.isBlank() || !signature.isBlank()) {
                target.update("""
                        insert into member_bios (user_id, content, is_public, signature, created_at, updated_at)
                        values (?, ?, ?, ?, ?, ?)""", userId, bio, member.bioPublic(), signature, created, created);
            }
            target.update("insert into twocpu_moved_members (user_id, moved_at) values (?, ?)", userId, context.clock().now());
            context.ids().remember(LegacyKind.MEMBER, member.username(), userId);
            taken.usernames().add(member.username());
            taken.nicknames().add(nickname);
            taken.nicknameKeys().add(NicknameLook.key(nickname));
            if (email != null) {
                taken.emails().add(email);
            }
        });
        context.report().add(ITEM, 1);
        if (member.passwordHash() == null && member.status() != MemberStatus.WITHDRAWN) {
            context.report().add("회원 비밀번호 다시 정해야 함", 1);
        }
    }

    private String uniqueNickname(Member member, Taken taken) {
        var base = member.nickname().isBlank() ? member.username() : member.nickname();
        base = base.length() > NICKNAME_MAX ? base.substring(0, NICKNAME_MAX) : base;
        var nickname = base;
        for (int n = 2; taken.nicknames().contains(nickname) || taken.nicknameKeys().contains(NicknameLook.key(nickname)); n++) {
            var suffix = "_" + n;
            nickname = (base.length() + suffix.length() > NICKNAME_MAX
                    ? base.substring(0, NICKNAME_MAX - suffix.length()) : base) + suffix;
        }
        return nickname;
    }

    private static Set<String> lower(Set<String> values) {
        var lowered = new java.util.HashSet<String>();
        values.forEach(value -> lowered.add(value.toLowerCase(Locale.ROOT)));
        return lowered;
    }

    private record Member(String username, String passwordHash, String nickname, LocalDateTime nicknameChanged,
                          String email, LocalDateTime emailVerified, int level, long points, LocalDateTime joined,
                          LocalDateTime lastLogin, MemberStatus status, LocalDateTime leftAt, String signature,
                          String bio, boolean bioPublic) {
    }

    private record Taken(Set<String> usernames, Set<String> nicknames, Set<String> nicknameKeys, Set<String> emails) {
    }
}
