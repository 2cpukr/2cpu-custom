package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.member.MyPageMenu;
import org.springframework.stereotype.Component;

import java.util.List;

/** 마이페이지 메뉴의 "광고": 광고를 신청한 적이 있는 회원만 광고센터의 "내 광고"로 갑니다. */
@Component
class SpotMenu implements MyPageMenu {

    private final SpotOrderRepository orders;

    SpotMenu(SpotOrderRepository orders) {
        this.orders = orders;
    }

    @Override
    public List<Item> items(Long memberId) {
        return orders.existsByUserIdAndStatusNot(memberId, SpotOrder.Status.CANCELED)
                ? List.of(new Item("spots", SpotController.MINE, "광고")) : List.of();
    }
}
