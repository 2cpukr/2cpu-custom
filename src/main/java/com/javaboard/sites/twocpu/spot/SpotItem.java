package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.banner.PlacedBanners;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** 신청에 든 광고 하나: 어느 자리에 언제부터 몇 주, 어떤 그림을. */
@Entity
@Table(name = "twocpu_spot_items")
public class SpotItem {

    static final int ALT = 200;
    static final int LINK = 500;
    static final int REASON = 200;

    public enum Status { REVIEW, APPROVED, REFUSED, STOPPED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "spot_id", nullable = false)
    private Long spotId;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    /** 나오는 마지막 날. */
    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(nullable = false)
    private int weeks;

    @Column(nullable = false)
    private int won;

    @Column(name = "image_file", nullable = false, length = 64)
    private String imageFile;

    @Column(name = "image_alt", nullable = false, length = ALT)
    private String imageAlt;

    @Column(name = "link_url", nullable = false, length = LINK)
    private String linkUrl;

    /** 바꿀 그림. 승인을 기다리는 동안에만 있습니다. */
    @Column(name = "next_image_file", length = 64)
    private String nextImageFile;

    @Column(name = "next_image_alt", length = ALT)
    private String nextImageAlt;

    @Column(name = "next_link_url", length = LINK)
    private String nextLinkUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.REVIEW;

    @Column(name = "refuse_reason", length = REASON)
    private String refuseReason;

    /** 입금 뒤 올린 배너. */
    @Column(name = "banner_id")
    private Long bannerId;

    @Column(name = "stopped_on")
    private LocalDate stoppedOn;

    /** 내렸을 때 돌려줄 돈. */
    private Integer refund;

    /** 돌려줄 돈을 보낸 때. */
    @Column(name = "refund_sent_at")
    private Instant refundSentAt;

    /** 시작했다고 회원에게 알린 때. */
    @Column(name = "start_told_at")
    private Instant startToldAt;

    /** 곧 끝난다고 회원에게 알린 때. */
    @Column(name = "end_told_at")
    private Instant endToldAt;

    protected SpotItem() {
    }

    SpotItem(Long spotId, LocalDate startsOn, int weeks, int won, PlacedBanners.Picture picture, boolean approved) {
        this.spotId = spotId;
        this.weeks = weeks;
        this.won = won;
        this.status = approved ? Status.APPROVED : Status.REVIEW;
        start(startsOn);
        show(picture);
    }

    void in(SpotOrder order) {
        orderId = order.getId();
    }

    final void start(LocalDate day) {
        startsOn = day;
        endsOn = lastDay(day, weeks);
    }

    static LocalDate lastDay(LocalDate start, int weeks) {
        return start.plusWeeks(weeks).minusDays(1);
    }

    final void show(PlacedBanners.Picture picture) {
        imageFile = picture.imageFile();
        imageAlt = picture.imageAlt();
        linkUrl = picture.linkUrl();
    }

    PlacedBanners.Picture picture() {
        return new PlacedBanners.Picture(imageFile, imageAlt, linkUrl);
    }

    /** 승인을 기다리는 바꿀 그림. 없으면 {@code null}. */
    PlacedBanners.Picture nextPicture() {
        return nextImageFile == null ? null : new PlacedBanners.Picture(nextImageFile, nextImageAlt, nextLinkUrl);
    }

    void ask(PlacedBanners.Picture picture) {
        nextImageFile = picture == null ? null : picture.imageFile();
        nextImageAlt = picture == null ? null : picture.imageAlt();
        nextLinkUrl = picture == null ? null : picture.linkUrl();
    }

    void approve() {
        status = Status.APPROVED;
    }

    void refuse(String reason) {
        status = Status.REFUSED;
        refuseReason = reason;
    }

    void placed(Long bannerId) {
        this.bannerId = bannerId;
    }

    /** 오늘 내리면 돌려줄 돈: 시작 전에는 모두, 시작한 뒤에는 내일부터 남은 날만큼(원 아래는 버림). */
    int refundOn(LocalDate today) {
        long left = today.isBefore(startsOn) ? weeks * 7L : Math.max(0, ChronoUnit.DAYS.between(today, endsOn));
        return Math.toIntExact(won * left / (weeks * 7L));
    }

    void stop(LocalDate today) {
        refund = refundOn(today);
        stoppedOn = today;
        status = Status.STOPPED;
        ask(null);
    }

    /** 내렸고, 돌려줄 돈을 아직 보내지 않았습니다. */
    boolean refundDue() {
        return refund != null && refund > 0 && refundSentAt == null;
    }

    void refundSent() {
        refundSentAt = Instant.now();
    }

    void toldStart() {
        startToldAt = Instant.now();
    }

    void toldEnd() {
        endToldAt = Instant.now();
    }

    /** 돈을 받고 올려, 아직 끝나지 않은 광고. */
    boolean live(LocalDate today) {
        return bannerId != null && status == Status.APPROVED && !today.isAfter(endsOn);
    }

    /** 지금 사이트에 나와야 하는 광고. */
    boolean showing(LocalDate today) {
        return live(today) && !today.isBefore(startsOn);
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public Long getSpotId() { return spotId; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public int getWeeks() { return weeks; }
    public int getWon() { return won; }
    public String getImageFile() { return imageFile; }
    public String getImageAlt() { return imageAlt; }
    public String getLinkUrl() { return linkUrl; }
    public Status getStatus() { return status; }
    public String getRefuseReason() { return refuseReason; }
    public Long getBannerId() { return bannerId; }
    public LocalDate getStoppedOn() { return stoppedOn; }
    public Integer getRefund() { return refund; }
    public Instant getStartToldAt() { return startToldAt; }
    public Instant getEndToldAt() { return endToldAt; }
}
