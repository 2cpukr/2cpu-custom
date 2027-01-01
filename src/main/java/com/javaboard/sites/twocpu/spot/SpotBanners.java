package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.banner.BannerFolderUse;
import com.javaboard.service.banner.PaidBanners;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;

/** 코어의 배너에 알리는 것: "광고" 표시를 붙일 배너와, 밤에 지우지 말 그림 파일. */
@Component
class SpotBanners implements PaidBanners, BannerFolderUse {

    /** 끝난 광고의 그림을 두는 날수(다시 사거나 "내 광고"에서 봄). */
    static final int KEEP_DAYS = 90;

    private final SpotItemRepository items;
    private final SpotSeats seats;

    SpotBanners(SpotItemRepository items, SpotSeats seats) {
        this.items = items;
        this.seats = seats;
    }

    @Override
    @Transactional(readOnly = true)
    public Collection<Long> paidBanners() {
        return items.findBannerIds(seats.today().minusDays(1));
    }

    @Override
    @Transactional(readOnly = true)
    public Collection<String> namesInUse() {
        var names = new ArrayList<>(items.findImages(seats.today().minusDays(KEEP_DAYS)));
        names.addAll(items.findNextImages());
        return names;
    }
}
