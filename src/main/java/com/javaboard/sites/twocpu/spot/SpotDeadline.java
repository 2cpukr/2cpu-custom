package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.settings.DisplayTime;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/** 승인된 신청이 입금을 기다리는 기한: 정한 날수 안이면서 첫 광고가 시작하기 전날까지. 그래도 내일까지는 기다립니다. */
@Component
class SpotDeadline {

    private final SpotSettings settings;
    private final DisplayTime displayTime;

    SpotDeadline(SpotSettings settings, DisplayTime displayTime) {
        this.settings = settings;
        this.displayTime = displayTime;
    }

    /** @param approved 승인된 광고들. 하나는 있어야 합니다. */
    void wait(SpotOrder order, List<SpotItem> approved) {
        var today = LocalDate.parse(displayTime.today());
        var last = today.plusDays(settings.waitingDays());
        var before = approved.stream().map(SpotItem::getStartsOn).min(Comparator.naturalOrder()).orElseThrow().minusDays(1);
        last = before.isBefore(last) ? before : last;
        var tomorrow = today.plusDays(1);
        order.wait(approved.stream().mapToInt(SpotItem::getWon).sum(), displayTime.endOf(last.isBefore(tomorrow) ? tomorrow : last));
    }
}
