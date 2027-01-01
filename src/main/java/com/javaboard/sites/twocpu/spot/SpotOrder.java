package com.javaboard.sites.twocpu.spot;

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

/** 광고 신청 하나. 든 광고({@link SpotItem})의 값을 합쳐 한 번에 입금합니다. */
@Entity
@Table(name = "twocpu_spot_orders")
public class SpotOrder {

    static final int DEPOSITOR = 40;

    /** 기한이 지난 것은 따로 적지 않습니다: 입금을 기다리는 채로 {@code expiresAt}이 지난 것입니다. */
    public enum Status { REVIEW, WAITING, PAID, CANCELED, REFUSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 회원이 완전히 지워지면 비웁니다. */
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, length = DEPOSITOR)
    private String depositor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.REVIEW;

    /** 보낼 돈. 승인하면 승인된 광고의 값만 합칩니다. */
    @Column(nullable = false)
    private int amount;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    /** 세금계산서를 받을 사업자등록번호 열 자리. 받지 않으면 {@code null}. */
    @Column(name = "business_no", length = 10)
    private String businessNo;

    @Column(name = "tax_email", length = 120)
    private String taxEmail;

    @Column(name = "tax_issued_at")
    private Instant taxIssuedAt;

    /** 발행한 세금계산서의 금액. */
    @Column(name = "tax_issued_won")
    private Integer taxIssuedWon;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SpotOrder() {
    }

    SpotOrder(Long userId, String depositor, int amount, String businessNo, String taxEmail) {
        this.userId = userId;
        this.depositor = depositor;
        this.amount = amount;
        this.businessNo = businessNo;
        this.taxEmail = taxEmail;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    /** 확인하는 중이거나 기한 안에서 입금을 기다림. 회원마다 하나만 있습니다. */
    boolean open(Instant now) {
        return status == Status.REVIEW || status == Status.WAITING && now.isBefore(expiresAt);
    }

    boolean expired(Instant now) {
        return status == Status.WAITING && !now.isBefore(expiresAt);
    }

    boolean wantsTax() {
        return businessNo != null;
    }

    void wait(int amount, Instant expiresAt) {
        this.status = Status.WAITING;
        this.amount = amount;
        this.expiresAt = expiresAt;
    }

    void refuse() {
        status = Status.REFUSED;
    }

    void cancel() {
        status = Status.CANCELED;
    }

    void pay() {
        status = Status.PAID;
        paidAt = Instant.now();
    }

    /** 세금계산서를 발행하거나, 발행한 뒤에 돈을 돌려주어 고쳐 발행해야 하는지. {@code kept}는 돌려준 것을 뺀 돈. */
    boolean taxDue(int kept) {
        return wantsTax() && status == Status.PAID && (taxIssuedAt == null ? kept > 0 : !Integer.valueOf(kept).equals(taxIssuedWon));
    }

    void issueTax(int kept) {
        taxIssuedAt = Instant.now();
        taxIssuedWon = kept;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getDepositor() { return depositor; }
    public Status getStatus() { return status; }
    public int getAmount() { return amount; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getPaidAt() { return paidAt; }
    public String getBusinessNo() { return businessNo; }
    public String getTaxEmail() { return taxEmail; }
    public Instant getTaxIssuedAt() { return taxIssuedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
