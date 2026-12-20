package com.javaboard.sites.twocpu.legacy;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 옛 번호 → 새 번호({@code twocpu_legacy_ids}). 종류마다 한 번 모두 읽어 두고(회원 수만 명도 몇 MB), 새로 옮긴 행은 같은
 * 트랜잭션에서 표와 메모리에 함께 적습니다. 다시 돌리면 이미 적힌 행을 건너뛰어 같은 글이 두 번 생기지 않습니다.
 */
@LegacyImportComponent
public class LegacyIds {

    private final JdbcTemplate jdbc;
    private final Map<LegacyKind, Map<String, Long>> known = new EnumMap<>(LegacyKind.class);

    public LegacyIds(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public synchronized Optional<Long> find(LegacyKind kind, String legacyKey) {
        return Optional.ofNullable(all(kind).get(legacyKey));
    }

    public synchronized boolean has(LegacyKind kind, String legacyKey) {
        return all(kind).containsKey(legacyKey);
    }

    /** 호출한 쪽의 트랜잭션에서 적습니다(그 행을 쓴 트랜잭션이 되돌려지면 메모리도 {@link #forget}으로). */
    public synchronized void remember(LegacyKind kind, String legacyKey, long newId) {
        jdbc.update("insert into twocpu_legacy_ids (kind, legacy_key, new_id) values (?, ?, ?)",
                kind.name(), legacyKey, newId);
        all(kind).put(legacyKey, newId);
    }

    /** 메모리에 읽어 둔 것을 버립니다(트랜잭션이 되돌려졌을 때 다시 읽게). */
    public synchronized void forget() {
        known.clear();
    }

    private Map<String, Long> all(LegacyKind kind) {
        return known.computeIfAbsent(kind, this::load);
    }

    private Map<String, Long> load(LegacyKind kind) {
        var map = new HashMap<String, Long>();
        jdbc.query("select legacy_key, new_id from twocpu_legacy_ids where kind = ?",
                rows -> { map.put(rows.getString(1), rows.getLong(2)); }, kind.name());
        return map;
    }
}
