package com.javaboard.sites.twocpu.seller;

import com.javaboard.service.message.MessageService;
import com.javaboard.sites.twocpu.token.TokenRefunds;
import com.javaboard.sites.twocpu.token.TokenSettings;
import org.springframework.stereotype.Component;

/** 판매자 신청의 결과와 판매자에서 빠진 것을 사이트가 보내는 쪽지로 알립니다. */
@Component
class SellerNotices {

    private final MessageService messages;
    private final TokenSettings tokens;

    SellerNotices(MessageService messages, TokenSettings tokens) {
        this.messages = messages;
        this.tokens = tokens;
    }

    void approved(Long memberId) {
        send(memberId, "장터 판매자가 되었습니다", "판매자 신청이 승인되었습니다. 이제 장터에 올린 글을 끌어 올릴 수 있습니다."
                + (tokens.selling() ? "\n\n글값은 포인트나 토큰으로 냅니다. 토큰은 마이페이지의 \"토큰\"에서 \"토큰 사기\"로 신청한 뒤 안내하는 계좌로"
                + " 입금하면 들어옵니다." : ""));
    }

    void refused(Long memberId) {
        send(memberId, "판매자 신청이 승인되지 않았습니다", SellerRequests.AGAIN_DAYS + "일 뒤에 다시 신청할 수 있습니다.");
    }

    /**
     * @param left     남은 토큰과 돌려줄 돈
     * @param canceled 입금을 기다리던 신청을 함께 취소했는지
     */
    void removed(Long memberId, TokenRefunds.Left left, boolean canceled) {
        var text = new StringBuilder("관리자가 장터 판매자에서 뺐습니다. 다시 하려면 판매자 안내에서 신청해 주세요.");
        if (left.tokens() > 0) {
            text.append("\n\n남은 토큰 %,d개는 판매자가 아닌 동안 쓸 수 없습니다.".formatted(left.tokens()));
            if (left.won() > 0) {
                text.append(" 돈으로 돌려받으면 %,d원입니다. 받을 계좌를 운영자에게 알려 주세요.".formatted(left.won()));
            }
        }
        if (canceled) {
            text.append("\n\n입금을 기다리던 토큰 신청은 취소했습니다. 아직 보내지 않았으면 보내지 마세요. 이미 보냈으면 운영자에게 알려 주세요.");
        }
        send(memberId, "장터 판매자에서 빠졌습니다", text.toString());
    }

    private void send(Long memberId, String title, String content) {
        messages.sendFromSite(memberId, title, content, null);
    }
}
