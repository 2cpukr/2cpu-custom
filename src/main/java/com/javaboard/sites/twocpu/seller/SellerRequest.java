package com.javaboard.sites.twocpu.seller;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** 회원 한 명의 판매자 신청이 지금 어떻게 되어 있는지. 파는 물건은 신청을 보는 동안만 둡니다. */
@Entity
@Table(name = "twocpu_seller_requests")
public class SellerRequest {

    static final int GOODS = 100;

    public enum Status {
        WAITING,
        /** 전에 판매자였던 회원의 기다리는 신청. */
        RETURNING,
        APPROVED,
        /** {@link SellerRequests#AGAIN_DAYS}일 동안 다시 신청할 수 없음. */
        REFUSED,
        /** 관리자가 판매자에서 뺌. 다시 신청할 수 있음. */
        REMOVED
    }

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(length = GOODS)
    private String goods;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status;

    /** 신청했거나 처리한 때. */
    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected SellerRequest() {
    }

    SellerRequest(Long userId) {
        this.userId = userId;
    }

    void apply(String goods) {
        change(status == Status.APPROVED || status == Status.REMOVED ? Status.RETURNING : Status.WAITING);
        this.goods = goods;
    }

    void end(Status how) {
        change(how);
        this.goods = null;
    }

    boolean isWaiting() {
        return status == Status.WAITING || status == Status.RETURNING;
    }

    private void change(Status status) {
        this.status = status;
        this.changedAt = Instant.now();
    }

    public Long getUserId() { return userId; }
    public String getGoods() { return goods; }
    public Status getStatus() { return status; }
    public Instant getChangedAt() { return changedAt; }
}
