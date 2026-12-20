package com.javaboard.sites.twocpu.legacy;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.PreparedStatement;
import java.util.HashSet;
import java.util.Set;

/** 새 DB에 쓰는 작은 도움 함수(번호를 돌려받는 insert, 이미 있는 값 읽기). */
final class LegacyWrites {

    private LegacyWrites() {
    }

    /** {@code id}가 IDENTITY인 표에 한 줄을 넣고 새 id를 돌려줍니다(H2·PostgreSQL·MariaDB 공통). */
    static long insert(JdbcTemplate jdbc, String sql, Object... args) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, new String[] {"id"});
            for (int i = 0; i < args.length; i++) {
                statement.setObject(i + 1, args[i]);
            }
            return statement;
        }, keys);
        var key = keys.getKeys() != null && keys.getKeys().size() == 1
                ? keys.getKeys().values().iterator().next() : keys.getKey();
        if (key == null) {
            throw new IllegalStateException("새 번호를 받지 못했습니다: " + sql);
        }
        return ((Number) key).longValue();
    }

    /** 한 칸의 값들(겹침 검사용). null은 빼고 그대로. */
    static Set<String> values(JdbcTemplate jdbc, String sql) {
        var found = new HashSet<String>();
        jdbc.query(sql, rows -> {
            var value = rows.getString(1);
            if (value != null) {
                found.add(value);
            }
        });
        return found;
    }
}
