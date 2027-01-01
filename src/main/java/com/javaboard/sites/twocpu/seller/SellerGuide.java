package com.javaboard.sites.twocpu.seller;

import com.javaboard.service.market.MarketBoardSkin;
import com.javaboard.sites.twocpu.token.TokenSellers;
import com.javaboard.sites.twocpu.token.TokenSettings;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** "판매자 안내"의 글. 값은 장터의 스킨 설정과 장터 토큰 설정에서 읽으므로 설정을 바꾸면 안내도 바뀝니다. */
@Component
class SellerGuide {

    private final TokenSellers sellers;
    private final TokenSettings tokens;

    SellerGuide(TokenSellers sellers, TokenSettings tokens) {
        this.sellers = sellers;
        this.tokens = tokens;
    }

    record Section(String title, List<String> lines) {
    }

    /** 판매자 그룹을 고른 장터가 없으면 비어 있습니다. */
    List<Section> sections() {
        return sellers.rules().map(rules -> {
            var gains = new ArrayList<String>();
            long percent = rules.number(MarketBoardSkin.RELIST_PERCENT);
            long days = rules.number(MarketBoardSkin.RELIST_DAYS);
            gains.add("판매 중인 글도, 끝난 글도 끌어 올려 목록 맨 위로 보낼 수 있습니다."
                    + (percent == 100 ? " 값은 새 글과 같습니다." : percent == 0 ? " 값은 들지 않습니다." : " 값은 새 글의 " + percent + "%입니다.")
                    + (days > 0 ? " 글을 쓴 지 " + days + "일 뒤부터 됩니다." : ""));
            if (tokens.selling()) {
                gains.add("글값을 포인트 대신 토큰으로 낼 수 있습니다. 글 하나에 토큰 %,d개, %,d원입니다."
                        .formatted(tokens.perPost(), (long) tokens.perPost() * tokens.won()));
            }
            if (tokens.topWeek() > 0 && tokens.selling()) {
                gains.add("글을 장터 맨 위에 1주 동안 광고할 수 있습니다. " + (tokens.sellsAlone()
                        ? "자리를 혼자 쓰면 토큰 %,d개, 다른 광고와 나눠 쓰면 %,d개입니다.".formatted(tokens.topWeek(), tokens.topShared())
                        : "토큰 %,d개입니다.".formatted(tokens.topShared())));
            }
            var differences = new ArrayList<String>();
            long refund = rules.number(MarketBoardSkin.REFUND_PERCENT);
            if (refund > 0) {
                differences.add("거래를 끝내도 낸 포인트의 " + refund + "%를 돌려받지 않습니다.");
            }
            differences.add("\"일반판매\"를 체크한 회원에게는 글이 보이지 않습니다."
                    + (tokens.topWeek() > 0 ? " 장터 맨 위의 광고는 보입니다." : ""));
            return List.of(new Section("판매자가 되면", gains), new Section("일반 회원과 다른 점", differences));
        }).orElse(List.of());
    }
}
