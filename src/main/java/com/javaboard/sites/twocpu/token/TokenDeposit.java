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

import java.time.Instant;

/** 페이싱크가 알려 준 입금 하나. 맞는 신청이 없으면 관리자가 볼 때까지 {@link Status#WAITING}으로 남습니다. */
@Entity
@Table(name = "twocpu_token_deposits")
public class TokenDeposit {

    static final int DEPOSITOR = 100;

    public enum Status {
        WAITING, USED, DISMISSED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, unique = true, length = 100)
    private String externalId;

    @Column(nullable = false, length = DEPOSITOR)
    private String depositor;

    @Column(nullable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.WAITING;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TokenDeposit() {
    }

    TokenDeposit(String externalId, String depositor, long amount, Instant receivedAt) {
        this.externalId = externalId;
        this.depositor = depositor;
        this.amount = amount;
        this.receivedAt = receivedAt;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    void close(Status status) {
        this.status = status;
    }

    public Long getId() { return id; }
    public String getExternalId() { return externalId; }
    public String getDepositor() { return depositor; }
    public long getAmount() { return amount; }
    public Status getStatus() { return status; }
    public Instant getReceivedAt() { return receivedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
