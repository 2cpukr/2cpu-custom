package com.javaboard.sites.twocpu.spot;

import com.javaboard.domain.banner.BannerScreen;
import com.javaboard.domain.banner.BannerSlot;
import com.javaboard.domain.banner.BannerSpot;
import com.javaboard.dto.banner.BannerGroupAdminView;
import com.javaboard.service.banner.BannerGroupAdminService;
import com.javaboard.service.banner.BannerSlotSettings;
import com.javaboard.sites.twocpu.token.SharedAccount;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 파는 자리가 사이트의 어디인지, 지금 팔 수 있는지. 배너 그룹이 없거나 그 위치를 꺼 두었거나 입금 받을 계좌가 없으면 팔지 않습니다. */
@Component
class SpotPlaces {

    private static final String NO_GROUP = "배너 그룹 없음";

    private final SpotRepository spots;
    private final BannerGroupAdminService groups;
    private final BannerSlotSettings slots;
    private final SharedAccount account;

    SpotPlaces(SpotRepository spots, BannerGroupAdminService groups, BannerSlotSettings slots, SharedAccount account) {
        this.spots = spots;
        this.groups = groups;
        this.slots = slots;
        this.account = account;
    }

    /**
     * @param slot  그 배너 그룹이 나오는 첫 위치(자리 그림에 씀). 없으면 {@code null}
     * @param where 나오는 화면(예: 모든 화면 (PC))
     * @param stopped 팔지 못하는 까닭. 팔 수 있으면 {@code null}
     */
    record Place(Spot spot, String group, BannerSlot slot, String where, String stopped) {
        boolean selling() {
            return stopped == null;
        }

        /** 배너를 올릴 그룹이 아직 있는지. */
        boolean hasGroup() {
            return !NO_GROUP.equals(stopped);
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
        return all.stream().map(spot -> place(spot, byId)).sorted(Comparator.comparingInt(SpotPlaces::order)).toList();
    }

    @Transactional(readOnly = true)
    public List<Place> selling() {
        return account.open() ? all().stream().filter(Place::selling).toList() : List.of();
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

    private Place place(Spot spot, Map<Long, BannerGroupAdminView> byId) {
        var group = byId.get(spot.getGroupId());
        if (group == null) {
            return new Place(spot, "지운 그룹", null, "", NO_GROUP);
        }
        var off = slots.off();
        var shown = group.spots().stream().filter(each -> !off.contains(each.slot())).toList();
        var slot = group.slots().stream().findFirst().orElse(null);
        return new Place(spot, group.name(), slot, where(shown.isEmpty() ? group.spots() : shown),
                !spot.isOpen() ? "안 팖" : !group.active() ? "꺼진 배너 그룹" : shown.isEmpty() ? "꺼진 배너 위치" : null);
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
