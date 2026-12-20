package com.javaboard.sites.twocpu.legacy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;

/**
 * 옛 2cpu.co.kr 번호 하나와 옮긴 뒤의 새 번호(V1000 {@code twocpu_legacy_ids}). 쓰기는 변환기({@link LegacyIds})가
 * 하고, 이 엔티티는 옛 주소를 넘길 때 읽기와 기동 때 표 검사({@code ddl-auto=validate})에 씁니다.
 */
@Entity
@Table(name = "twocpu_legacy_ids")
@IdClass(LegacyId.Key.class)
public class LegacyId {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private LegacyKind kind;

    @Id
    @Column(name = "legacy_key", length = 300)
    private String legacyKey;

    @Column(name = "new_id", nullable = false)
    private Long newId;

    protected LegacyId() {
    }

    public LegacyKind getKind() { return kind; }
    public String getLegacyKey() { return legacyKey; }
    public Long getNewId() { return newId; }

    public record Key(LegacyKind kind, String legacyKey) implements Serializable {
        public Key() {
            this(null, null);
        }
    }
}
