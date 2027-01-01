package com.javaboard.sites.twocpu.legacy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** 옛 사이트에서 옮긴 회원과 옮긴 때(V1003). 쓰기는 변환기({@link MemberImportStep})가 합니다. */
@Entity
@Table(name = "twocpu_moved_members")
public class MovedMember {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "moved_at", nullable = false)
    private Instant movedAt;

    protected MovedMember() {
    }

    public Long getUserId() { return userId; }
    public Instant getMovedAt() { return movedAt; }
}
