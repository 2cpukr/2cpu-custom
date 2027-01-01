package com.javaboard.sites.twocpu;

import com.javaboard.support.VisitorAccessTestSupport;

import java.util.List;

/**
 * 로그인하지 않은 방문자에게 열린 주소는 코어가 연 것과 아래 목록뿐입니다(javaboard {@code VisitorAccessTestSupport}).
 * 방문자에게 여는 2cpu 화면을 만들면 여기에 더합니다.
 */
class TwoCpuVisitorAccessTest extends VisitorAccessTestSupport {

    @Override
    protected List<String> alsoOpen() {
        return List.of("GET /bbs/board.php", // 옛 글 주소(legacy/LegacyUrlController)
                "GET /seller", // 판매자 안내(seller/SellerController)
                "GET /spots", // 광고센터의 "광고 사기"(spot/SpotController)
                "POST /hooks/paysync"); // 입금 알림, 서명이 맞아야 받음(token/PaySyncController)
    }
}
