package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.message.MessageService;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/** 광고를 산 회원에게 사이트가 보내는 쪽지. 이미 지워진 회원에게는 보내지 않습니다. */
@Component
class SpotNotices {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    private static final String WHERE = "\n\n광고센터의 \"내 광고\"에서 볼 수 있습니다.";

    private final MessageService messages;
    private final SpotRepository spots;

    SpotNotices(MessageService messages, SpotRepository spots) {
        this.messages = messages;
        this.spots = spots;
    }

    static String period(LocalDate from, LocalDate to) {
        return DAY.format(from) + " ~ " + DAY.format(to);
    }

    static String won(long won) {
        return String.format("%,d원", won);
    }

    /** 모두 확인했습니다: 보낼 돈이나, 모두 거절한 까닭. */
    void reviewed(SpotOrder order, List<SpotItem> items, String account, String until) {
        var refused = items.stream().filter(item -> item.getStatus() == SpotItem.Status.REFUSED).toList();
        var why = refused.isEmpty() ? "" : "\n\n승인되지 않은 광고\n" + refused.stream()
                .map(item -> name(item) + ": " + item.getRefuseReason()).collect(Collectors.joining("\n"));
        if (order.getStatus() == SpotOrder.Status.REFUSED) {
            send(order, "광고가 승인되지 않았습니다", why.strip() + "\n\n고쳐서 다시 신청할 수 있습니다.");
        } else {
            send(order, "광고가 승인되었습니다", until + "까지 아래로 입금하면 시작하는 날에 저절로 나갑니다.\n\n보낼 돈: " + won(order.getAmount())
                    + "\n계좌: " + account + "\n입금자 이름: " + order.getDepositor() + why + WHERE);
        }
    }

    void paid(SpotOrder order, List<SpotItem> items) {
        send(order, "광고 입금을 확인했습니다", items.stream().map(item -> name(item) + " " + period(item.getStartsOn(), item.getEndsOn()))
                .collect(Collectors.joining("\n")) + WHERE);
    }

    void started(SpotOrder order, SpotItem item) {
        send(order, "광고가 시작됐습니다", name(item) + " 광고가 나오고 있습니다. " + DAY.format(item.getEndsOn()) + "까지 나옵니다." + WHERE);
    }

    /** @param selling 그 상품을 지금도 파는지 */
    void ending(SpotOrder order, SpotItem item, boolean selling) {
        send(order, "광고가 곧 끝납니다", name(item) + " 광고가 " + DAY.format(item.getEndsOn()) + "에 끝납니다."
                + (selling ? "\n\n더 내려면 광고센터의 \"내 광고\"에서 \"1주 더\"를 눌러 주세요." : WHERE));
    }

    void pictureChanged(SpotOrder order, SpotItem item) {
        send(order, "광고 그림을 바꿨습니다", name(item) + " 광고가 이제 새 그림으로 나옵니다." + WHERE);
    }

    void pictureRefused(SpotOrder order, SpotItem item, String reason) {
        send(order, "바꿀 그림이 승인되지 않았습니다", name(item) + ": " + reason + "\n\n지금 그림이 그대로 나옵니다." + WHERE);
    }

    void stopped(SpotOrder order, SpotItem item) {
        send(order, "광고를 내렸습니다", name(item) + " 광고를 내렸습니다." + (item.getRefund() > 0
                ? "\n\n" + won(item.getRefund()) + "을 돌려드립니다." : "") + WHERE);
    }

    private String name(SpotItem item) {
        return spots.findById(item.getSpotId()).map(Spot::getName).orElse("배너");
    }

    private void send(SpotOrder order, String title, String content) {
        if (order.getUserId() != null) {
            messages.sendFromSite(order.getUserId(), title, content, null);
        }
    }
}
