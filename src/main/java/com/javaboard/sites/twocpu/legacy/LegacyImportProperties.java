package com.javaboard.sites.twocpu.legacy;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * 변환기 설정 {@code twocpu.legacy-import.*}(custom/application.yml이 환경변수에서 읽음, 비밀번호는 환경변수에만).
 *
 * @param enabled      변환기를 켬. 켜면 기동하면서 {@code mode}대로 돌고 끝나면 프로그램을 끝냅니다.
 * @param mode         {@code report}(옛 DB를 읽어 옮길 게시판·수만 보임, 아무것도 쓰지 않음) 또는 {@code import}.
 * @param exitWhenDone 끝나면 프로그램을 끝냄(테스트만 false).
 * @param url          옛 DB JDBC 주소(예: {@code jdbc:mariadb://127.0.0.1:3306/old2cpu}).
 * @param username     옛 DB 계정.
 * @param password     옛 DB 비밀번호(환경변수 {@code TWOCPU_LEGACY_DB_PASSWORD}).
 * @param tablePrefix  옛 표 이름 앞부분(그누보드4 기본 {@code g4_}).
 * @param timeZone     옛 DB 시각의 시간대(옛 사이트는 한국 시각으로 저장).
 * @param boards       옛 게시판({@code bo_table}) → 새 게시판 코드. 없는 게시판은 같은 코드의 새 게시판으로 옮기고, 그것도
 *                     없으면 건너뜁니다.
 * @param members      옛 아이디({@code mb_id}) → 새 사이트 아이디. 새 사이트에 이미 있는 아이디가 옛 회원 본인일 때만 적습니다.
 *                     그 옛 회원의 글·댓글을 그 계정이 쓴 것으로 잇고, 계정의 정보는 바꾸지 않습니다.
 */
@ConfigurationProperties("twocpu.legacy-import")
public record LegacyImportProperties(boolean enabled, String mode, Boolean exitWhenDone, String url, String username,
                                     String password, String tablePrefix, String timeZone,
                                     Map<String, String> boards, Map<String, String> members) {

    public LegacyImportProperties {
        mode = mode == null || mode.isBlank() ? "report" : mode.trim();
        exitWhenDone = exitWhenDone == null || exitWhenDone;
        tablePrefix = tablePrefix == null || tablePrefix.isBlank() ? "g4_" : tablePrefix.trim();
        timeZone = timeZone == null || timeZone.isBlank() ? "Asia/Seoul" : timeZone.trim();
        boards = boards == null ? Map.of() : Map.copyOf(boards);
        members = members == null ? Map.of() : Map.copyOf(members);
    }

    public boolean importing() {
        return "import".equalsIgnoreCase(mode);
    }

    public String table(String name) {
        return tablePrefix + name;
    }
}
