package com.javaboard.sites.twocpu.spot;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/** 광고 상품 하나(파는 자리): 배너 그룹과 그림 크기, 1주 값, 번갈아 나올 광고 수. */
@Entity
@Table(name = "twocpu_spots")
public class Spot {

    static final int NAME = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 배너 그룹. 관리자가 지우면 더 팔지 않습니다({@link SpotPlaces}). */
    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Column(nullable = false, length = NAME)
    private String name;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(name = "week_won", nullable = false)
    private int weekWon;

    @Column(nullable = false)
    private int seats;

    @Column(name = "is_open", nullable = false)
    private boolean open;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Spot() {
    }

    Spot(Long groupId, String name, int width, int height, int weekWon, int seats, boolean open) {
        change(groupId, name, width, height, weekWon, seats, open);
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    final void change(Long groupId, String name, int width, int height, int weekWon, int seats, boolean open) {
        this.groupId = groupId;
        this.name = name;
        this.width = width;
        this.height = height;
        this.weekWon = weekWon;
        this.seats = seats;
        this.open = open;
    }

    /** 복사한 배너 그룹이 이어받으면 그 그룹에서 팝니다. */
    void sellIn(Long group) {
        groupId = group;
    }

    public Long getId() { return id; }
    public Long getGroupId() { return groupId; }
    public String getName() { return name; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getWeekWon() { return weekWon; }
    public int getSeats() { return seats; }
    public boolean isOpen() { return open; }
}
