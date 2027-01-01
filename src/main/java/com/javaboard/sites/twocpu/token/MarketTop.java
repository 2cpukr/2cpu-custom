package com.javaboard.sites.twocpu.token;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Duration;
import java.time.Instant;

/** 장터 맨 위 광고 하나: 어느 글을 언제부터 언제까지, 단독인지 공유인지, 토큰 몇 개로. 늘리면 같은 줄의 끝과 토큰이 늘어납니다. */
@Entity
@Table(name = "twocpu_market_tops",
        uniqueConstraints = @UniqueConstraint(name = "uk_twocpu_market_tops_place", columnNames = {"board_id", "place"}))
public class MarketTop {

    /** 한 번에 사는 기간. */
    static final Duration WEEK = Duration.ofDays(7);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "board_id", nullable = false)
    private Long boardId;

    /** 끌어 올리면 새 글로 바뀝니다. */
    @Column(name = "article_id", nullable = false)
    private Long articleId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 지금까지 낸 토큰. */
    @Column(nullable = false)
    private int tokens;

    /** 단독: 한 자리를 혼자 씁니다. 아니면 공유: 남은 자리에서 다른 공유 광고와 돌아가며 보입니다. */
    @Column(nullable = false)
    private boolean alone;

    /** 단독이 쓰는 자리의 번호(1부터). 공유이거나 끝났으면 비어 있습니다. 한 자리를 둘이 사지 못하게 게시판마다 하나뿐입니다. */
    @Column
    private Integer place;

    /** 단독 자리가 나기를 기다리는 예약. 시작하면 {@code startsAt}과 {@code endsAt}을 그때로 다시 적습니다. */
    @Column(nullable = false)
    private boolean waiting;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    /** 끝난 때. 비어 있으면 아직입니다. */
    @Column(name = "ended_at")
    private Instant endedAt;

    /** 곧 끝난다고 알린 끝. 늘리면 {@code endsAt}과 달라져 다시 알립니다. */
    @Column(name = "told_until")
    private Instant toldUntil;

    protected MarketTop() {
    }

    MarketTop(Long boardId, Long articleId, Long userId, int tokens, Integer place, Instant startsAt) {
        this.boardId = boardId;
        this.articleId = articleId;
        this.userId = userId;
        this.tokens = tokens;
        this.alone = place != null;
        this.place = place;
        this.startsAt = startsAt;
        this.endsAt = startsAt.plus(WEEK);
    }

    /** 다음에 나는 단독 자리의 예약. */
    static MarketTop reservation(Long boardId, Long articleId, Long userId, int tokens, Instant now) {
        var top = new MarketTop(boardId, articleId, userId, tokens, null, now);
        top.alone = true;
        top.waiting = true;
        return top;
    }

    /** 예약한 광고를 시작합니다. */
    void begin(int place, Instant now) {
        this.waiting = false;
        this.place = place;
        this.startsAt = now;
        this.endsAt = now.plus(WEEK);
    }

    void extend(int tokens) {
        this.tokens += tokens;
        this.endsAt = endsAt.plus(WEEK);
    }

    void moveTo(Long articleId) {
        this.articleId = articleId;
    }

    void end(Instant at) {
        this.endedAt = at;
        this.place = null;
    }

    void told() {
        this.toldUntil = endsAt;
    }

    /** 아직 시작하지 않은 예약. */
    boolean reserved() {
        return endedAt == null && waiting;
    }

    boolean running(Instant now) {
        return endedAt == null && !waiting && now.isBefore(endsAt);
    }

    public Long getId() { return id; }
    public Long getBoardId() { return boardId; }
    public Long getArticleId() { return articleId; }
    public Long getUserId() { return userId; }
    public int getTokens() { return tokens; }
    public boolean isAlone() { return alone; }
    public boolean isWaiting() { return waiting; }
    public Integer getPlace() { return place; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public Instant getEndedAt() { return endedAt; }
    public Instant getToldUntil() { return toldUntil; }
}
