package com.javaboard.sites.twocpu.spot;

import com.javaboard.domain.banner.Banner;
import com.javaboard.service.banner.BannerRooms;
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

/**
 * 날마다 자리가 얼마나 찼는지. 관리자가 직접 올린 배너도 나오는 비율만큼 자리를 차지하고, 배너 그룹이 끝난 뒤의 날은 팔지 않습니다. 팔기 전에는 {@link #hold}로 자리를 잡고 세어, 같은
 * 순간의 신청도 정한 광고 수를 넘지 않습니다.
 */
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
    public Taken taken(Collection<SpotPlaces.Place> places) {
        return count(places.stream().map(SpotPlaces.Place::spot).toList(), others(places), ends(places), NO_ORDER);
    }

    /** 새로 팔 자리들을 잡고 셉니다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Taken hold(Collection<SpotPlaces.Place> places) {
        return count(spots.lock(places.stream().map(place -> place.spot().getId()).toList()), others(places), ends(places), NO_ORDER);
    }

    /** {@code order}가 산 자리들을 잡고, 다른 회원이 산 것만 셉니다: 그 뒤에 관리자가 배너를 올렸어도 산 날에 나옵니다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Taken holdFor(SpotOrder order, Collection<Long> spotIds) {
        return count(spots.lock(spotIds), Map.of(), Map.of(), order.getId());
    }

    private static Map<Long, List<BannerRooms.Other>> others(Collection<SpotPlaces.Place> places) {
        return places.stream().collect(Collectors.toMap(place -> place.spot().getId(), SpotPlaces.Place::others));
    }

    private static Map<Long, Instant> ends(Collection<SpotPlaces.Place> places) {
        return places.stream().filter(place -> place.until() != null).collect(Collectors.toMap(place -> place.spot().getId(), SpotPlaces.Place::until));
    }

    private Taken count(Collection<Spot> spots, Map<Long, List<BannerRooms.Other>> others, Map<Long, Instant> ends, Long exceptOrder) {
        var taken = new Taken(spots.stream().collect(Collectors.toMap(Spot::getId, Function.identity())), others, ends, displayTime, today());
        if (!spots.isEmpty()) {
            items.findTaken(taken.spots.keySet(), taken.today, Instant.now(), exceptOrder)
                    .forEach(each -> taken.add(each.spotId(), each.from(), each.to()));
        }
        return taken;
    }

    /** 자리마다 날마다 찬 수. */
    static final class Taken {

        private final Map<Long, Spot> spots;
        private final Map<Long, List<BannerRooms.Other>> others;
        private final Map<Long, Instant> ends;
        private final DisplayTime displayTime;
        private final LocalDate today;
        private final Map<Long, Map<LocalDate, Integer>> counts = new HashMap<>();

        private Taken(Map<Long, Spot> spots, Map<Long, List<BannerRooms.Other>> others, Map<Long, Instant> ends, DisplayTime displayTime,
                      LocalDate today) {
            this.spots = spots;
            this.others = others;
            this.ends = ends;
            this.displayTime = displayTime;
            this.today = today;
        }

        Optional<Spot> spot(Long id) {
            return Optional.ofNullable(spots.get(id));
        }

        void add(Long spotId, LocalDate from, LocalDate to) {
            var days = counts.computeIfAbsent(spotId, id -> new HashMap<>());
            (from.isBefore(today) ? today : from).datesUntil(to.plusDays(1)).forEach(day -> days.merge(day, 1, Integer::sum));
        }

        private int sold(Spot spot, LocalDate day) {
            return counts.getOrDefault(spot.getId(), Map.of()).getOrDefault(day, 0);
        }

        /** 그날 나오는, 직접 올린 배너들. */
        private List<BannerRooms.Other> own(Spot spot, LocalDate day) {
            var others = this.others.getOrDefault(spot.getId(), List.of());
            if (others.isEmpty()) {
                return others;
            }
            var start = displayTime.startOf(day);
            var end = displayTime.endOf(day);
            return others.stream().filter(other -> (other.startsAt() == null || other.startsAt().isBefore(end))
                    && (other.endsAt() == null || other.endsAt().isAfter(start))).toList();
        }

        /** 팔린 광고는 비율이 모두 같아(EVEN_SHARE), 직접 올린 배너는 비율을 더해 그 몇 개 몫인지 셉니다. */
        private boolean full(Spot spot, LocalDate day) {
            int shares = own(spot, day).stream().mapToInt(BannerRooms.Other::share).sum();
            return sold(spot, day) + Math.ceilDiv(shares, Banner.EVEN_SHARE) >= spot.getSeats();
        }

        /** 배너 그룹이 그날 끝까지 나오지 않습니다. */
        private boolean past(Spot spot, LocalDate day) {
            var end = ends.get(spot.getId());
            return end != null && displayTime.endOf(day).isAfter(end);
        }

        /** {@code start}부터 {@code weeks}주가 배너 그룹이 끝난 뒤까지 가면 팔 수 있는 마지막 날. 그렇지 않으면 비어 있습니다. */
        Optional<LocalDate> lastDay(Spot spot, LocalDate start, int weeks) {
            if (!past(spot, start.plusWeeks(weeks).minusDays(1))) {
                return Optional.empty();
            }
            var day = LocalDate.parse(displayTime.lastDay(ends.get(spot.getId())));
            return Optional.of(past(spot, day) ? day.minusDays(1) : day);
        }

        int soldToday(Spot spot) {
            return sold(spot, today);
        }

        int ownToday(Spot spot) {
            return own(spot, today).size();
        }

        boolean fullToday(Spot spot) {
            return full(spot, today);
        }

        boolean free(Spot spot, LocalDate start, int weeks) {
            return start.datesUntil(start.plusWeeks(weeks)).noneMatch(day -> full(spot, day) || past(spot, day));
        }

        /** {@code from}이나 그 뒤에서 처음으로 {@code weeks}주가 비는 시작일. */
        Optional<LocalDate> firstFree(Spot spot, LocalDate from, int weeks) {
            return from.datesUntil(today.plusDays(LAST + 1L)).filter(day -> free(spot, day, weeks)).findFirst();
        }

        /** 달력에서 줄을 그을 날들: 다 팔렸거나 배너 그룹이 끝난 뒤. */
        List<LocalDate> fullDays(Spot spot) {
            return today.datesUntil(today.plusDays(LAST + 1L).plusWeeks(WEEKS.getLast())).filter(day -> full(spot, day) || past(spot, day)).toList();
        }
    }
}
