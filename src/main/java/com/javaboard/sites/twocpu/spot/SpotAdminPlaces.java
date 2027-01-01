package com.javaboard.sites.twocpu.spot;

import com.javaboard.domain.banner.BannerSlot;
import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.service.banner.BannerGroupAdminService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 관리자 "배너 판매"의 광고 상품 표와, 상품을 더할 때 고르는 배너 그룹. */
@Component
class SpotAdminPlaces {

    private static final Pattern SIZE = Pattern.compile("(\\d+)×(\\d+)px.*");

    private final SpotPlaces places;
    private final SpotSeats seats;
    private final BannerGroupAdminService groups;
    private final SpotSettings settings;
    private final SpotFix fix;
    private final AdminMenuAccess access;

    SpotAdminPlaces(SpotPlaces places, SpotSeats seats, BannerGroupAdminService groups, SpotSettings settings, SpotFix fix, AdminMenuAccess access) {
        this.places = places;
        this.seats = seats;
        this.groups = groups;
        this.settings = settings;
        this.fix = fix;
        this.access = access;
    }

    /**
     * @param groupHref 그 배너 그룹의 줄. 그룹이 없거나 이 관리자가 열 수 없으면 {@code null}
     * @param now       지금 나오는 것: 판 것과 직접 올린 것의 수
     * @param sale      파는지. {@code fix}는 못 파는 까닭을 고칠 화면(없으면 {@code null})
     */
    record PlaceRow(Long id, Long groupId, String name, String group, String groupHref, int width, int height, int won, int seats, String now,
                    boolean open, Sale sale, String why, String fix) {
    }

    enum Sale { OPEN, CLOSED, STOPPED, FULL }

    /** @param width 그 위치에 정해진 그림 크기. 없으면 가로로 긴 그림의 흔한 크기 */
    record GroupChoice(Long id, String name, String slot, int width, int height) {
    }

    @Transactional(readOnly = true)
    public List<PlaceRow> rows() {
        var all = places.all();
        var taken = seats.taken(all);
        boolean groupsOpen = access.canRead(BannerGroupAdminService.MENU);
        return all.stream().map(place -> {
            var spot = place.spot();
            var stopped = !spot.isOpen() || !place.selling() ? place.stopped() : settings.selling() ? null : SpotFix.NO_ACCOUNT;
            var sale = !spot.isOpen() ? Sale.CLOSED : stopped != null ? Sale.STOPPED : taken.fullToday(spot) ? Sale.FULL : Sale.OPEN;
            return new PlaceRow(spot.getId(), spot.getGroupId(), spot.getName(), place.group(),
                    place.hasGroup() && groupsOpen ? "/admin/" + BannerGroupAdminService.MENU + "#group-" + spot.getGroupId() : null,
                    spot.getWidth(), spot.getHeight(), spot.getWeekWon(), spot.getSeats(), now(taken.soldToday(spot), taken.ownToday(spot)), spot.isOpen(),
                    sale, why(sale, place, taken), sale == Sale.STOPPED ? fix.href(stopped, spot.getGroupId()) : null);
        }).toList();
    }

    private static String now(int sold, int own) {
        return sold == 0 && own == 0 ? "0개" : Stream.of(sold == 0 ? null : "판 것 " + sold + "개", own == 0 ? null : "직접 올린 것 " + own + "개")
                .filter(Objects::nonNull).collect(Collectors.joining(", "));
    }

    private static String why(Sale sale, SpotPlaces.Place place, SpotSeats.Taken taken) {
        return switch (sale) {
            case OPEN, CLOSED -> null;
            case STOPPED -> place.selling() ? SpotFix.NO_ACCOUNT
                    : place.slot() == BannerSlot.HOME_COLUMN && "나올 곳 없음".equals(place.stopped()) ? "첫 화면에 나올 곳이 없음" : place.stopped();
            case FULL -> taken.ownToday(place.spot()) > 0 ? "직접 올린 배너를 끄면 더 팔 수 있음" : null;
        };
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
}
