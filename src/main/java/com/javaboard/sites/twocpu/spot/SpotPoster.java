package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.banner.PlacedBanners;
import com.javaboard.service.settings.DisplayTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 돈을 받은 신청의 배너를 올립니다. 시작하는 날이 지난 뒤에 돈이 들어왔거나, 기한이 지나 그 사이 자리가 찼으면 오늘부터 처음으로 비는
 * 기간으로 옮깁니다.
 */
@Component
class SpotPoster {

    private static final int NAME = 100;

    private final SpotItemRepository items;
    private final SpotPlaces places;
    private final SpotSeats seats;
    private final SpotPictures pictures;
    private final PlacedBanners banners;
    private final SpotNotices notices;
    private final DisplayTime displayTime;

    SpotPoster(SpotItemRepository items, SpotPlaces places, SpotSeats seats, SpotPictures pictures, PlacedBanners banners,
               SpotNotices notices, DisplayTime displayTime) {
        this.items = items;
        this.places = places;
        this.seats = seats;
        this.pictures = pictures;
        this.banners = banners;
        this.notices = notices;
        this.displayTime = displayTime;
    }

    /** @return 올릴 배너 그룹이나 그림이 없으면 아무것도 하지 않고 {@code false} */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean post(SpotOrder order) {
        var approved = items.findByOrderIdInOrderByIdAsc(List.of(order.getId())).stream()
                .filter(item -> item.getStatus() == SpotItem.Status.APPROVED).toList();
        var spotIds = approved.stream().map(SpotItem::getSpotId).distinct().toList();
        if (places.all().stream().anyMatch(place -> spotIds.contains(place.spot().getId()) && !place.hasGroup())
                || !approved.stream().allMatch(item -> pictures.exists(item.getImageFile()))) {
            return false;
        }
        var taken = seats.holdFor(order, spotIds);
        for (var item : approved) {
            var spot = taken.spot(item.getSpotId()).orElseThrow();
            var today = seats.today();
            var from = item.getStartsOn().isBefore(today) ? today : item.getStartsOn();
            item.start(taken.firstFree(spot, from, item.getWeeks()).orElse(from));
            taken.add(spot.getId(), item.getStartsOn(), item.getEndsOn());
            item.placed(banners.place(spot.getGroupId(), name(item), item.picture(),
                    displayTime.startOf(item.getStartsOn()), displayTime.endOf(item.getEndsOn())));
            if (item.getStartsOn().equals(today)) {
                item.toldStart(); // 입금을 확인했다는 쪽지로 압니다.
            }
        }
        order.pay();
        notices.paid(order, approved);
        return true;
    }

    /** 배너 관리와 통계에서 알아볼 이름. */
    private static String name(SpotItem item) {
        var name = "광고 " + item.getId() + ": " + item.getImageAlt();
        if (name.length() <= NAME) {
            return name;
        }
        return name.substring(0, Character.isHighSurrogate(name.charAt(NAME - 1)) ? NAME - 1 : NAME);
    }
}
