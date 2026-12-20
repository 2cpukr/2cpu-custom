package com.javaboard.sites.twocpu.legacy;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Set;

/**
 * 옛 표 한 줄. 실제 DB에 없는 칸은 빈 값으로 읽습니다(설치 SQL과 다른 DB에서도 돌게).
 */
public final class LegacyRow {

    private final ResultSet rows;
    private final Set<String> columns;

    public LegacyRow(ResultSet rows, Set<String> columns) {
        this.rows = rows;
        this.columns = columns;
    }

    public String text(String column) throws SQLException {
        if (!columns.contains(column.toLowerCase(Locale.ROOT))) {
            return "";
        }
        var value = rows.getString(column);
        return value == null ? "" : value;
    }

    public long number(String column) throws SQLException {
        var value = text(column).trim();
        if (value.isEmpty()) {
            return 0;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException notNumber) {
            return 0;
        }
    }
}
