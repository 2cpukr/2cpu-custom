package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.settings.DisplayTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 날마다 자리가 얼마나 찼는지. 차지하기 전에는 {@link #hold}로 자리를 잡고 세어, 같은 순간의 신청도 정한 광고 수를 넘지 않습니다. */
@Component
class SpotSeats {

    /** 신청할 수 있는 첫 시작일(오늘부터): 그림을 확인하고 입금할 시간. 이어서 나갈 광고는 내일부터. */
    static final int FIRST = 3;
    static final int FIRST_AGAIN = 1;
    /** 가장 늦은 시작일(오늘부터). */
    static final int LAST = 90;
    static final List<Integer> WEEKS = List.of(1, 2, 4);

    private static final Long NO_ORDER = 0L;

    private final SpotRepository spots;
    private final SpotItemRepository items;
    private final DisplayTime displayTime;

    SpotSeats(SpotRepository spots, SpotItemRepository items, DisplayTime displayTime) {
        this.spots = spots;
        this.items = items;
        this.displayTime = displayTime;
    }

    LocalDate today() {
        return LocalDate.parse(displayTime.today());
    }

    /** 오늘부터 찬 자리를 셉니다. */
    @Transactional(readOnly = true)
    public Taken taken(Collection<Spot> spots) {
        return count(spots, NO_ORDER);
    }

    /** 자리들을 잡고 셉니다. {@code order}가 이미 차지한 것은 세지 않습니다(없으면 {@code null}). */
    @Transactional(propagation = Propagation.MANDATORY)
    public Taken hold(Collection<Long> spotIds, Long order) {
        return count(spots.lock(spotIds), order == null ? NO_ORDER : order);
    }

    private Taken count(Collection<Spot> spots, Long exceptOrder) {
        var taken = new Taken(spots.stream().collect(Collectors.toMap(Spot::getId, Function.identity())), today());
        if (!spots.isEmpty()) {
            items.findTaken(taken.spots.keySet(), taken.today, Instant.now(), exceptOrder)
                    .forEach(each -> taken.add(each.spotId(), each.from(), each.to()));
        }
        return taken;
    }

    /** 자리마다 날마다 찬 수. */
    static final class Taken {

        private final Map<Long, Spot> spots;
        private final LocalDate today;
        private final Map<Long, Map<LocalDate, Integer>> counts = new HashMap<>();

        private Taken(Map<Long, Spot> spots, LocalDate today) {
            this.spots = spots;
            this.today = today;
        }

        Optional<Spot> spot(Long id) {
            return Optional.ofNullable(spots.get(id));
        }

        void add(Long spotId, LocalDate from, LocalDate to) {
            var days = counts.computeIfAbsent(spotId, id -> new HashMap<>());
            (from.isBefore(today) ? today : from).datesUntil(to.plusDays(1)).forEach(day -> days.merge(day, 1, Integer::sum));
        }

        private int on(Long spotId, LocalDate day) {
            return counts.getOrDefault(spotId, Map.of()).getOrDefault(day, 0);
        }

        private boolean full(Spot spot, LocalDate day) {
            return on(spot.getId(), day) >= spot.getSeats();
        }

        boolean free(Spot spot, LocalDate start, int weeks) {
            return start.datesUntil(start.plusWeeks(weeks)).noneMatch(day -> full(spot, day));
        }

        /** {@code from}이나 그 뒤에서 처음으로 {@code weeks}주가 비는 시작일. */
        Optional<LocalDate> firstFree(Spot spot, LocalDate from, int weeks) {
            return from.datesUntil(today.plusDays(LAST + 1L)).filter(day -> free(spot, day, weeks)).findFirst();
        }

        /** 달력에서 줄을 그을 날들. */
        List<LocalDate> fullDays(Spot spot) {
            return today.datesUntil(today.plusDays(LAST + 1L).plusWeeks(WEEKS.getLast())).filter(day -> full(spot, day)).toList();
        }

        /** 오늘부터 {@code weeks}주 동안 찬 칸(한 칸은 광고 하나의 1주). */
        long weeksTaken(Spot spot, int weeks) {
            return Math.round(today.datesUntil(today.plusWeeks(weeks)).mapToInt(day -> on(spot.getId(), day)).sum() / 7.0);
        }
    }
}
