package com.javaboard.sites.twocpu.spot;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.service.system.JobLabel;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.stream.Collectors;

/** 광고를 산 회원에게 시작한 날과 끝나기 사흘 전에 쪽지를 보냅니다. 광고마다 한 번씩이고, 밤에는 보내지 않습니다. */
@Component
class SpotReminders {

    /** 끝나기 며칠 전에 알리는지. */
    static final int BEFORE = 3;
    /** 서버가 꺼져 있어 시작한 날에 못 알렸으면 이만큼 뒤까지 알립니다. */
    private static final int LATE = 2;

    private final SpotItemRepository items;
    private final SpotPlaces places;
    private final SpotHidden hidden;
    private final SpotSeats seats;
    private final SpotLocks locks;
    private final SpotNotices notices;
    private final TransactionTemplate transaction;

    SpotReminders(SpotItemRepository items, SpotPlaces places, SpotHidden hidden, SpotSeats seats, SpotLocks locks, SpotNotices notices,
                  TransactionTemplate transaction) {
        this.items = items;
        this.places = places;
        this.hidden = hidden;
        this.seats = seats;
        this.locks = locks;
        this.notices = notices;
        this.transaction = transaction;
    }

    @JobLabel("배너 광고의 시작과 끝 알리기")
    @Scheduled(cron = "0 10 9-20 * * *", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    public void run() {
        var today = seats.today();
        var live = items.findLive(today);
        var starting = live.stream().filter(item -> starting(item, today)).toList();
        if (!starting.isEmpty()) {
            var unseen = hidden.of(starting); // 안 나오는 광고를 나온다고 알리지 않습니다.
            starting.stream().filter(item -> !unseen.containsKey(item.getId())).forEach(item -> tellStart(item.getId(), today));
        }
        var ending = live.stream().filter(item -> ending(item, today)).toList();
        if (!ending.isEmpty()) {
            var selling = places.selling().stream().map(place -> place.spot().getId()).collect(Collectors.toSet());
            ending.forEach(item -> tellEnd(item.getId(), today, selling.contains(item.getSpotId())));
        }
    }

    private static boolean starting(SpotItem item, LocalDate today) {
        return item.getStartToldAt() == null && item.showing(today) && !item.getStartsOn().isBefore(today.minusDays(LATE));
    }

    private static boolean ending(SpotItem item, LocalDate today) {
        return item.getEndToldAt() == null && item.showing(today) && !today.isBefore(item.getEndsOn().minusDays(BEFORE));
    }

    private void tellStart(Long itemId, LocalDate today) {
        transaction.executeWithoutResult(status -> {
            var held = locks.item(itemId);
            if (starting(held.item(), today)) {
                held.item().toldStart();
                notices.started(held.order(), held.item());
            }
        });
    }

    /** 이미 이어서 산 회원에게는 알리지 않습니다. */
    private void tellEnd(Long itemId, LocalDate today, boolean selling) {
        transaction.executeWithoutResult(status -> {
            var held = locks.item(itemId);
            var item = held.item();
            if (ending(item, today) && (held.order().getUserId() == null
                    || items.countNext(held.order().getUserId(), item.getSpotId(), item.getEndsOn(), Instant.now()) == 0)) {
                item.toldEnd();
                notices.ending(held.order(), item, selling);
            }
        });
    }
}
