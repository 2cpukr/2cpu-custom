package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.banner.BannerSales;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;

/** 코어의 배너 관리 화면에 알리는 것: 팔린 배너(거기서는 바꾸지 않음)와, 파는 배너 그룹의 값. */
@Component
class SpotBannerSales implements BannerSales {

    private final SpotItemRepository items;
    private final SpotPlaces places;
    private final SpotSeats seats;
    private final SpotSettings settings;

    SpotBannerSales(SpotItemRepository items, SpotPlaces places, SpotSeats seats, SpotSettings settings) {
        this.items = items;
        this.places = places;
        this.seats = seats;
        this.settings = settings;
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
        return places.all().stream().filter(place -> place.spot().isOpen()).map(place -> new Offer(place.spot().getGroupId(),
                place.selling() && settings.selling() ? "파는 중, 1주 " + SpotNotices.won(place.spot().getWeekWon()) : "지금은 못 팖")).toList();
    }
}
