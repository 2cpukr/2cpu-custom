package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.banner.BannerRooms;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** 돈을 받았는데 지금 사이트에 안 나오는 광고와 그 까닭(꺼진 위치, 꺼진 그룹, 앞 배너에 가려짐 등). */
@Component
class SpotHidden {

    private final SpotItemRepository items;
    private final BannerRooms rooms;
    private final SpotSeats seats;

    SpotHidden(SpotItemRepository items, BannerRooms rooms, SpotSeats seats) {
        this.items = items;
        this.rooms = rooms;
        this.seats = seats;
    }

    /** 광고 번호마다 안 나오는 까닭. 나오고 있거나 나올 때가 아닌 것은 없습니다. */
    @Transactional(readOnly = true)
    public Map<Long, String> of(Collection<SpotItem> items) {
        var today = seats.today();
        var showing = items.stream().filter(item -> item.showing(today)).toList();
        var why = rooms.hidden(showing.stream().map(SpotItem::getBannerId).toList());
        var hidden = new HashMap<Long, String>();
        showing.stream().filter(item -> why.containsKey(item.getBannerId())).forEach(item -> hidden.put(item.getId(), why.get(item.getBannerId())));
        return hidden;
    }

    @Transactional(readOnly = true)
    public int count() {
        return of(items.findLive(seats.today())).size();
    }
}
