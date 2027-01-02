package com.javaboard.sites.twocpu.spot;

import com.javaboard.domain.banner.BannerScreen;
import com.javaboard.domain.banner.BannerSlot;
import com.javaboard.domain.banner.BannerSpot;
import com.javaboard.dto.banner.BannerGroupAdminView;
import com.javaboard.service.banner.BannerGroupAdminService;
import com.javaboard.service.banner.BannerRooms;
import com.javaboard.service.banner.BannerSlotSettings;
import com.javaboard.service.settings.DisplayTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 광고 상품이 사이트의 어디에 나오는지, 지금 팔 수 있는지. 사도 아무에게도 안 보일 상품(배너 그룹이 없음, 꺼진 그룹이나 위치, 앞 배너에 가려짐)과
 * 입금 받을 계좌가 없을 때는 팔지 않습니다.
 */
@Component
class SpotPlaces {

    static final String CLOSED = "안 팖";
    static final String NO_GROUP = "지운 배너 그룹";
    static final String ENDING = "그룹 기간 곧 끝남";
    static final String ONE_ONLY = "맨 앞 배너만 나오는 위치라 1개만 팔 수 있음";

    private final SpotRepository spots;
    private final BannerGroupAdminService groups;
    private final BannerSlotSettings slots;
    private final BannerRooms rooms;
    private final SpotItemRepository items;
    private final SpotSettings settings;
    private final DisplayTime displayTime;

    SpotPlaces(SpotRepository spots, BannerGroupAdminService groups, BannerSlotSettings slots, BannerRooms rooms, SpotItemRepository items,
               SpotSettings settings, DisplayTime displayTime) {
        this.spots = spots;
        this.groups = groups;
        this.slots = slots;
        this.rooms = rooms;
        this.items = items;
        this.settings = settings;
        this.displayTime = displayTime;
    }

    /**
     * @param slot  그 배너 그룹이 나오는 첫 위치(자리 그림에 씀). 없으면 {@code null}
     * @param where 나오는 화면(예: 모든 화면 (PC))
     * @param stopped 팔지 못하는 까닭. 팔 수 있으면 {@code null}
     * @param others 그 배너 그룹에 관리자가 직접 올려 번갈아 나오는 배너
     * @param until 그 배너 그룹이 나오는 마지막 때(바로 이어받을 복사한 그룹이 있으면 그 끝). 그때까지만 팝니다. 계속 나오면 {@code null}
     */
    record Place(Spot spot, String group, BannerSlot slot, String where, String stopped, List<BannerRooms.Other> others, Instant until) {
        boolean selling() {
            return stopped == null;
        }

        /** 배너를 올릴 그룹이 아직 있는지. */
        boolean hasGroup() {
            return slot != null || !NO_GROUP.equals(group);
        }
    }

    /** 자리 모두, 사이트에서 보이는 순서로. */
    @Transactional(readOnly = true)
    public List<Place> all() {
        var all = spots.findAllByOrderByIdAsc();
        if (all.isEmpty()) {
            return List.of();
        }
        var byId = groups.findAll().stream().collect(Collectors.toMap(BannerGroupAdminView::id, Function.identity()));
        var around = rooms.of(all.stream().map(Spot::getGroupId).toList(), items.findLiveBannerIds(LocalDate.parse(displayTime.today())));
        return all.stream().map(spot -> place(spot, byId, around)).sorted(Comparator.comparingInt(SpotPlaces::order)).toList();
    }

    @Transactional(readOnly = true)
    public List<Place> selling() {
        return settings.selling() ? all().stream().filter(Place::selling).toList() : List.of();
    }

    /** 머리글의 자리부터, 그다음은 배너 위치의 순서대로. */
    private static int order(Place place) {
        var slot = place.slot();
        return slot == null ? Integer.MAX_VALUE
                : switch (slot) {
                    case HEADER_LARGE -> -2;
                    case HEADER_SMALL -> -1;
                    default -> slot.ordinal();
                };
    }

    private Place place(Spot spot, Map<Long, BannerGroupAdminView> byId, Map<Long, BannerRooms.Room> around) {
        var group = byId.get(spot.getGroupId());
        var room = around.get(spot.getGroupId());
        if (group == null || room == null) {
            return new Place(spot, NO_GROUP, null, "", spot.isOpen() ? NO_GROUP : CLOSED, List.of(), null);
        }
        var off = slots.off();
        var shown = group.spots().stream().filter(each -> !off.contains(each.slot())).toList();
        var slot = group.slots().stream().findFirst().orElse(null);
        return new Place(spot, group.name(), slot, where(shown.isEmpty() ? group.spots() : shown),
                !spot.isOpen() ? CLOSED : room.hidden() != null ? room.hidden() : room.fixed() && spot.getSeats() > 1 ? ONE_ONLY
                        : ending(room.until()) ? ENDING : null, room.others(), room.until());
    }

    /** 지금 신청해도 가장 짧은 광고가 다 나오기 전에 그룹이 끝나는지. */
    private boolean ending(Instant until) {
        var today = LocalDate.parse(displayTime.today());
        return until != null && displayTime.endOf(today.plusDays(SpotSeats.FIRST).plusWeeks(SpotSeats.WEEKS.getFirst()).minusDays(1)).isAfter(until);
    }

    private static String where(List<BannerSpot> shown) {
        var screens = shown.stream().map(BannerSpot::screen).distinct().sorted().map(SpotPlaces::name).collect(Collectors.joining(", "));
        return shown.stream().anyMatch(each -> each.slot().page() == BannerSlot.Page.EVERY) ? "모든 화면 (" + screens + ")" : screens;
    }

    private static String name(BannerScreen screen) {
        return switch (screen) {
            case PC -> "PC";
            case PHONE -> "휴대폰";
            case APP -> "앱";
        };
    }
}
