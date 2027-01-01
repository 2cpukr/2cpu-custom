package com.javaboard.sites.twocpu.token;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;

/** 토큰 사기 신청 하나: 얼마를 어떤 이름으로 보낼지. 입금이 확인되면 토큰이 들어갑니다. */
@Entity
@Table(name = "twocpu_token_orders")
public class TokenOrder {

    static final int DEPOSITOR = 40;

    /** 기한이 지났어도 관리자가 입금을 이을 수 있는 동안. */
    static final Duration LATE = Duration.ofDays(30);

    /** 기한이 지난 것은 따로 적지 않습니다: 기다리는 채로 {@code expiresAt}이 지난 것입니다. */
    public enum Status {
        WAITING, AUTO, MANUAL, CANCELED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 회원이 완전히 지워지면 비웁니다. */
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private int tokens;

    @Column(nullable = false)
    private int amount;

    @Column(nullable = false, length = DEPOSITOR)
    private String depositor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.WAITING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected TokenOrder() {
    }

    TokenOrder(Long userId, int tokens, int amount, String depositor, Instant expiresAt) {
        this.userId = userId;
        this.tokens = tokens;
        this.amount = amount;
        this.depositor = depositor;
        this.expiresAt = expiresAt;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    boolean waiting(Instant now) {
        return status == Status.WAITING && now.isBefore(expiresAt);
    }

    /** 관리자가 "입금 확인"을 누를 수 있음: 기다리는 것과, 기한이 지났어도 {@link #LATE} 안의 것. */
    boolean payable(Instant now) {
        return status == Status.WAITING && userId != null && now.isBefore(expiresAt.plus(LATE));
    }

    void cancel() {
        status = Status.CANCELED;
    }

    /** 돈이 들어왔습니다. 관리자가 신청과 다른 입금을 이으면 들어온 돈과 넣은 토큰이 남습니다. */
    void pay(Status how, int tokens, int amount) {
        this.status = how;
        this.tokens = tokens;
        this.amount = amount;
        this.paidAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public int getTokens() { return tokens; }
    public int getAmount() { return amount; }
    public String getDepositor() { return depositor; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getPaidAt() { return paidAt; }
}
