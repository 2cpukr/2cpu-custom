package com.javaboard.sites.twocpu.spot;

import com.javaboard.dto.member.LogPersonal;
import com.javaboard.service.banner.BannerImageStore;
import com.javaboard.service.banner.PlacedBanners;
import com.javaboard.service.member.MemberDisplayNames;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 관리자 "배너 판매" 화면의 확인할 광고와 신청 내역. 회원의 닉네임은 가리고 "개인정보 보기"로 엽니다. */
@Component
class SpotAdminView {

    static final String MENU = "twocpu-spots";
    static final String PATH = "/admin/" + MENU;

    private static final int PAGE_SIZE = 20;
    private static final int MOST = 50;

    private final SpotOrderRepository orders;
    private final SpotItemRepository items;
    private final SpotRepository spots;
    private final SpotSeats seats;
    private final MemberDisplayNames names;
    private final SpotHidden hidden;
    private final SpotFix fix;

    SpotAdminView(SpotOrderRepository orders, SpotItemRepository items, SpotRepository spots, SpotSeats seats, MemberDisplayNames names,
                  SpotHidden hidden, SpotFix fix) {
        this.orders = orders;
        this.items = items;
        this.spots = spots;
        this.seats = seats;
        this.names = names;
        this.hidden = hidden;
        this.fix = fix;
    }

    /** @param change 이미 나오는 광고의 바꿀 그림이면 참 */
    record ReviewRow(Long id, boolean change, String imageUrl, String alt, String link, int width, int height, String name, String period, int won) {
    }

    record Reviews(long total, List<ReviewRow> rows) {
    }

    /**
     * @param hidden 나와야 하는데 안 나오는 까닭. 잘 나오면 {@code null}이고, {@code fix}는 고칠 화면(없으면 {@code null})
     * @param live   아직 끝나지 않아 내릴 수 있는지
     * @param refund 내렸을 때 돌려줄(돌려준) 돈이나, 지금 내리면 돌려줄 돈
     * @param due    내렸고, 그 돈을 아직 보내지 않았는지
     */
    record ItemRow(Long id, String name, String period, int won, String state, String hidden, String fix, boolean live, int refund, boolean due) {
    }

    /** @param tax 세금계산서: 발행할 것, 발행함, 고쳐 발행할 것 등. 받지 않으면 {@code null} */
    record OrderRow(Long id, String member, boolean named, String depositor, int amount, boolean payable, String tax, boolean taxDue, List<ItemRow> items) {
    }

    @Transactional(readOnly = true)
    public Reviews reviews() {
        var found = items.findToReview(Limit.of(MOST));
        var byId = spots();
        return new Reviews(found.size() < MOST ? found.size() : items.countToReview(), found.stream().map(item -> {
            boolean change = item.nextPicture() != null;
            PlacedBanners.Picture picture = change ? item.nextPicture() : item.picture();
            var spot = byId.get(item.getSpotId());
            return new ReviewRow(item.getId(), change, BannerImageStore.url(picture.imageFile()), picture.imageAlt(), picture.linkUrl(),
                    spot.getWidth(), spot.getHeight(), spot.getName(), SpotNotices.period(item.getStartsOn(), item.getEndsOn()), item.getWon());
        }).toList());
    }

    private Map<Long, Spot> spots() {
        return spots.findAll().stream().collect(Collectors.toMap(Spot::getId, Function.identity()));
    }

    @Transactional(readOnly = true)
    public Page<OrderRow> orders(int page) {
        var found = orders.findAllByOrderByIdDesc(PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        var byOrder = items.findByOrderIdInOrderByIdAsc(found.map(SpotOrder::getId).toList()).stream()
                .collect(Collectors.groupingBy(SpotItem::getOrderId));
        var members = names.of(found.stream().map(SpotOrder::getUserId).filter(Objects::nonNull).toList());
        var byId = spots();
        var today = seats.today();
        var unseen = hidden.of(byOrder.values().stream().flatMap(List::stream).toList());
        return found.map(order -> new OrderRow(order.getId(), order.getUserId() == null ? null : names.shownNameOf(members, order.getUserId()),
                names.masks(members, order.getUserId()),
                order.getDepositor(), order.getAmount(), order.getStatus() == SpotOrder.Status.WAITING && order.getUserId() != null,
                tax(order, kept(order, byOrder)), order.taxDue(kept(order, byOrder)),
                byOrder.getOrDefault(order.getId(), List.of()).stream().map(item -> {
                    var spot = byId.get(item.getSpotId());
                    var why = unseen.get(item.getId());
                    return new ItemRow(item.getId(), spot.getName(), SpotNotices.period(item.getStartsOn(), item.getEndsOn()), item.getWon(),
                            state(order, item, today), why, why == null ? null : fix.href(why, spot.getGroupId()), item.live(today),
                            item.getRefund() != null ? item.getRefund() : item.refundOn(today), item.refundDue());
                }).toList()));
    }

    /** 받은 돈에서 돌려준(돌려줄) 것을 뺀 돈. 세금계산서는 이 금액으로 발행합니다. */
    private static int kept(SpotOrder order, Map<Long, List<SpotItem>> byOrder) {
        return order.getAmount() - byOrder.getOrDefault(order.getId(), List.of()).stream().map(SpotItem::getRefund).filter(Objects::nonNull)
                .mapToInt(Integer::intValue).sum();
    }

    private static String tax(SpotOrder order, int kept) {
        if (!order.wantsTax()) {
            return null;
        }
        if (order.getTaxIssuedAt() != null) {
            return order.taxDue(kept) ? "고쳐 발행할 것" : "발행함";
        }
        return order.getStatus() != SpotOrder.Status.PAID ? "입금 뒤" : kept > 0 ? "발행할 것" : "없음";
    }

    private static String state(SpotOrder order, SpotItem item, LocalDate today) {
        if (order.getStatus() == SpotOrder.Status.CANCELED) {
            return "취소";
        }
        return switch (item.getStatus()) {
            case REVIEW -> "확인 전";
            case REFUSED -> "거절";
            case STOPPED -> "내림";
            case APPROVED -> order.getStatus() == SpotOrder.Status.REVIEW ? "승인"
                    : order.expired(Instant.now()) ? "기한 지남" : order.getStatus() == SpotOrder.Status.WAITING ? "입금 기다림"
                    : today.isBefore(item.getStartsOn()) ? "시작 전" : today.isAfter(item.getEndsOn()) ? "끝남" : "게시 중";
        };
    }

    @Transactional(readOnly = true)
    public Optional<LogPersonal> personal(long orderId) {
        return orders.findById(orderId).filter(order -> order.getUserId() != null)
                .map(order -> LogPersonal.named(order.getUserId(), names.known(order.getUserId()), null));
    }

    /** 세금계산서를 받을 회원. 회원이 지워졌어도 발행할 수 있게 누구인지 없이 남깁니다. */
    @Transactional(readOnly = true)
    public Optional<LogPersonal> taxPayer(long orderId) {
        return orders.findById(orderId).filter(SpotOrder::wantsTax)
                .map(order -> LogPersonal.named(order.getUserId(), order.getUserId() == null ? null : names.known(order.getUserId()), null));
    }

    /** 세금계산서에 적을 것. 금액은 돌려준 돈을 뺀 것입니다. */
    record Tax(String businessNo, String email, String depositor, int amount) {
    }

    @Transactional(readOnly = true)
    public Optional<Tax> tax(Long orderId) {
        return orders.findById(orderId).filter(SpotOrder::wantsTax).map(order -> new Tax(
                order.getBusinessNo().replaceFirst("(\\d{3})(\\d{2})(\\d{5})", "$1-$2-$3"), order.getTaxEmail(), order.getDepositor(),
                Math.toIntExact(order.getAmount() - items.sumRefunds(orderId))));
    }
}
