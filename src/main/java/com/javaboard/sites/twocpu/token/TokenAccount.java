package com.javaboard.sites.twocpu.token;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** 회원이 지금 가진 토큰. {@link TokenLedger}만 바꿉니다. */
@Entity
@Table(name = "twocpu_token_accounts")
public class TokenAccount {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private long balance;

    /** 오래 오지 않아 토큰이 남아 있다고 알린 때({@link TokenIdleNotices}). */
    @Column(name = "idle_told_at", updatable = false)
    private Instant idleToldAt;

    protected TokenAccount() {
    }

    TokenAccount(Long userId) {
        this.userId = userId;
    }

    void add(long delta) {
        balance += delta;
    }

    public Long getUserId() { return userId; }
    public Instant getIdleToldAt() { return idleToldAt; }
    public long getBalance() { return balance; }
}
