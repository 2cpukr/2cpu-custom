package com.javaboard.sites.twocpu.spot;

import com.javaboard.domain.banner.BannerSlot;
import com.javaboard.service.banner.BannerGroupAdminService;
import com.javaboard.service.banner.BannerSlotSettings;
import com.javaboard.sites.twocpu.token.SharedAccount;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

/** 관리자 "배너 판매"의 파는 자리 표와, 자리를 더할 때 고르는 배너 그룹. */
@Component
class SpotAdminPlaces {

    /** "4주에 찬 칸"의 주 수. */
    private static final int WEEKS = 4;
    private static final Pattern SIZE = Pattern.compile("(\\d+)×(\\d+)px.*");

    private final SpotPlaces places;
    private final SpotSeats seats;
    private final BannerGroupAdminService groups;
    private final BannerSlotSettings slots;
    private final SharedAccount account;

    SpotAdminPlaces(SpotPlaces places, SpotSeats seats, BannerGroupAdminService groups, BannerSlotSettings slots, SharedAccount account) {
        this.places = places;
        this.seats = seats;
        this.groups = groups;
        this.slots = slots;
        this.account = account;
    }

    record PlaceRow(Long id, Long groupId, String name, String group, int width, int height, int won, int seats, long taken, int room,
                    boolean open, String state) {
    }

    /** @param width 그 위치에 정해진 그림 크기. 없으면 가로로 긴 그림의 흔한 크기 */
    record GroupChoice(Long id, String name, String slot, int width, int height) {
    }

    @Transactional(readOnly = true)
    public List<PlaceRow> rows() {
        var all = places.all();
        var taken = seats.taken(all.stream().map(SpotPlaces.Place::spot).toList());
        return all.stream().map(place -> {
            var spot = place.spot();
            return new PlaceRow(spot.getId(), spot.getGroupId(), spot.getName(), place.group(), spot.getWidth(), spot.getHeight(), spot.getWeekWon(),
                    spot.getSeats(), taken.weeksTaken(spot, WEEKS), spot.getSeats() * WEEKS, spot.isOpen(), state(place));
        }).toList();
    }

    private String state(SpotPlaces.Place place) {
        if (!place.selling()) {
            return place.stopped();
        }
        return place.slot() != null && place.spot().getSeats() > 1 && slots.fixed().contains(place.slot()) ? "파는 중 (첫 배너만 나오는 위치)" : "파는 중";
    }

    @Transactional(readOnly = true)
    public List<GroupChoice> groups() {
        return groups.findAll().stream().map(group -> {
            var slot = group.slots().stream().findFirst();
            var size = SIZE.matcher(slot.map(BannerSlot::size).orElse(""));
            boolean known = size.matches();
            return new GroupChoice(group.id(), group.name(), slot.map(BannerSlot::label).orElse(group.name()),
                    known ? Integer.parseInt(size.group(1)) : 728, known ? Integer.parseInt(size.group(2)) : 90);
        }).toList();
    }

    public boolean account() {
        return account.open();
    }
}
