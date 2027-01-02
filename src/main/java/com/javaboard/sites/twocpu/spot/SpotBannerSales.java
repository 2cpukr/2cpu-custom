package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.banner.BannerSales;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/** 코어의 배너 관리 화면에 알리는 것: 팔린 배너(거기서는 바꾸지 않음)와, 파는 배너 그룹의 값. 복사한 그룹이 이어받으면 상품도 그 그룹으로 옮깁니다. */
@Component
class SpotBannerSales implements BannerSales {

    private final SpotRepository spots;
    private final SpotItemRepository items;
    private final SpotPlaces places;
    private final SpotSeats seats;
    private final SpotSettings settings;
    private final SpotFix fix;

    SpotBannerSales(SpotRepository spots, SpotItemRepository items, SpotPlaces places, SpotSeats seats, SpotSettings settings,
                    SpotFix fix) {
        this.spots = spots;
        this.items = items;
        this.places = places;
        this.seats = seats;
        this.settings = settings;
        this.fix = fix;
    }

    @Override
    public String menu() {
        return SpotAdminView.MENU;
    }

    @Override
    @Transactional(readOnly = true)
    public Collection<Long> soldBanners() {
        return items.findLiveBannerIds(seats.today());
    }

    @Override
    @Transactional(readOnly = true)
    public Collection<Offer> offers() {
        return places.all().stream().filter(place -> place.spot().isOpen()).map(this::offer).toList();
    }

    private Offer offer(SpotPlaces.Place place) {
        var group = place.spot().getGroupId();
        var stopped = place.selling() ? settings.selling() ? null : SpotFix.NO_ACCOUNT : place.stopped();
        return stopped == null ? new Offer(group, "파는 중, 1주 " + SpotNotices.won(place.spot().getWeekWon()))
                : new Offer(group, "멈춤", SpotFix.sentence(stopped), fix.of(stopped, group));
    }

    /** 상품이 새 배너 그룹을 팝니다. 그 그룹을 이미 다른 상품이 팔면 그대로 둡니다(배너 그룹 하나는 상품 하나로만 팖). */
    @Override
    @Transactional
    public boolean moveTo(Long from, Long to) {
        var spot = spots.findFirstByGroupIdOrderById(from);
        if (spot.isPresent() && spots.findFirstByGroupIdOrderById(to).isPresent()) {
            return false;
        }
        spot.ifPresent(one -> spots.lock(List.of(one.getId())).forEach(held -> held.sellIn(to)));
        return true;
    }
}
