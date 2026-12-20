package com.javaboard.sites.twocpu.legacy;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 옛 DB(그누보드4, MySQL·MariaDB) 읽기 전용. 실제 DB는 설치 SQL과 칸이 다를 수 있어(불당팩 업그레이드, 사이트에서 더한
 * 칸) 표와 칸이 있는지 먼저 묻고, 있는 칸만 읽습니다. 글이 많아도 메모리에 다 올리지 않게 한 줄씩 넘깁니다.
 */
@LegacyImportComponent
public class LegacySource {

    /** 표 이름은 옛 DB 설정(접두어·bo_table)에서 오므로 이 글자만 받습니다(SQL에 그대로 넣기 때문). */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,64}");
    private static final int FETCH_SIZE = 1000;

    private final JdbcTemplate jdbc;
    private final LegacyImportProperties properties;
    private final Map<String, Set<String>> columns = new ConcurrentHashMap<>();

    public LegacySource(LegacyImportProperties properties) {
        if (properties.url() == null || properties.url().isBlank()) {
            throw new IllegalStateException("twocpu.legacy-import.url(TWOCPU_LEGACY_DB_URL)에 옛 DB 주소를 넣으세요.");
        }
        var dataSource = new DriverManagerDataSource(properties.url(), properties.username(), properties.password());
        this.jdbc = new JdbcTemplate(dataSource);
        this.jdbc.setFetchSize(FETCH_SIZE);
        this.properties = properties;
    }

    /** 접두어를 붙인 옛 표 이름(예: {@code member} → {@code g4_member}). */
    public String table(String name) {
        return checked(properties.table(name));
    }

    /** 게시판 {@code bo_table}의 글 표(그누보드4 {@code g4_write_<bo_table>}). */
    public String writeTable(String boTable) {
        return checked(properties.table("write_" + boTable));
    }

    public boolean exists(String table) {
        return !columns(table).isEmpty();
    }

    /** 표의 칸 이름(소문자). 표가 없으면 빈 집합. */
    public Set<String> columns(String table) {
        return columns.computeIfAbsent(checked(table), this::readColumns);
    }

    /** {@code wanted} 가운데 표에 있는 칸만, 그 순서대로. */
    public List<String> present(String table, List<String> wanted) {
        var have = columns(table);
        return wanted.stream().filter(column -> have.contains(column.toLowerCase(Locale.ROOT))).toList();
    }

    public void each(String sql, RowCallbackHandler handler, Object... args) {
        jdbc.query(sql, handler, args);
    }

    public <T> List<T> list(String sql, Class<T> type, Object... args) {
        return jdbc.queryForList(sql, type, args);
    }

    public long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private Set<String> readColumns(String table) {
        try {
            return jdbc.execute((java.sql.Connection connection) -> {
                var found = new HashSet<String>();
                try (var statement = connection.createStatement();
                     var rows = statement.executeQuery("select * from " + table + " where 1 = 0")) {
                    var meta = rows.getMetaData();
                    for (int i = 1; i <= meta.getColumnCount(); i++) {
                        found.add(meta.getColumnLabel(i).toLowerCase(Locale.ROOT));
                    }
                } catch (SQLException missing) {
                    return Set.<String>of();
                }
                return Set.copyOf(found);
            });
        } catch (RuntimeException failed) {
            return Set.of();
        }
    }

    private static String checked(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("옛 표 이름이 올바르지 않습니다: " + name);
        }
        return name;
    }
}
