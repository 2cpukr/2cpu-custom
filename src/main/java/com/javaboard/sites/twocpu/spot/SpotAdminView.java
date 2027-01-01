package com.javaboard.sites.twocpu.spot;

import com.javaboard.dto.member.LogPersonal;
import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.service.admin.dashboard.AdminTodo;
import com.javaboard.service.admin.dashboard.AdminTodoSource;
import com.javaboard.service.banner.BannerImageStore;
import com.javaboard.service.banner.PlacedBanners;
import com.javaboard.service.member.MemberDisplayNames;
import org.springframework.core.annotation.Order;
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

/** 관리자 "배너 판매" 화면의 확인할 광고와 신청 내역, 대시보드의 할 일. 회원의 닉네임은 가리고 "개인정보 보기"로 엽니다. */
@Component
@Order(65)
class SpotAdminView implements AdminTodoSource {

    static final String MENU = "twocpu-spots";
    static final String PATH = "/admin/" + MENU;

    private static final int PAGE_SIZE = 20;
    private static final int MOST = 50;

    private final SpotOrderRepository orders;
    private final SpotItemRepository items;
    private final SpotRepository spots;
    private final SpotSeats seats;
    private final MemberDisplayNames names;
    private final AdminMenuAccess menuAccess;

    SpotAdminView(SpotOrderRepository orders, SpotItemRepository items, SpotRepository spots, SpotSeats seats, MemberDisplayNames names,
                  AdminMenuAccess menuAccess) {
        this.orders = orders;
        this.items = items;
        this.spots = spots;
        this.seats = seats;
        this.names = names;
        this.menuAccess = menuAccess;
    }

    /** @param change 이미 나오는 광고의 바꿀 그림이면 참 */
    record ReviewRow(Long id, boolean change, String imageUrl, String alt, String link, int width, int height, String name, String period, int won) {
    }

    record Reviews(long total, List<ReviewRow> rows) {
    }

    /** @param refund 내렸을 때 돌려준 돈이나, 지금 내리면 돌려줄 돈 */
    record ItemRow(Long id, String name, String period, int won, String state, boolean live, int refund) {
    }

    /** @param tax 세금계산서: 발행할 것, 발행함, 받지 않으면 {@code null} */
    record OrderRow(Long id, String member, String depositor, int amount, boolean payable, String tax, boolean taxDue, List<ItemRow> items) {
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
        return found.map(order -> new OrderRow(order.getId(), order.getUserId() == null ? null : MemberDisplayNames.maskedNameOf(members, order.getUserId()),
                order.getDepositor(), order.getAmount(), order.getStatus() == SpotOrder.Status.WAITING && order.getUserId() != null,
                !order.wantsTax() ? null : order.getTaxIssuedAt() != null ? "발행함" : order.getStatus() == SpotOrder.Status.PAID ? "발행할 것" : "입금 뒤",
                order.wantsTax() && order.getTaxIssuedAt() == null && order.getStatus() == SpotOrder.Status.PAID,
                byOrder.getOrDefault(order.getId(), List.of()).stream().map(item -> new ItemRow(item.getId(), byId.get(item.getSpotId()).getName(),
                        SpotNotices.period(item.getStartsOn(), item.getEndsOn()), item.getWon(), state(order, item, today), item.live(today),
                        item.getRefund() != null ? item.getRefund() : item.refundOn(today))).toList()));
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

    /** 세금계산서에 적을 것. */
    record Tax(String businessNo, String email, String depositor, int amount) {
    }

    @Transactional(readOnly = true)
    public Optional<Tax> tax(Long orderId) {
        return orders.findById(orderId).filter(SpotOrder::wantsTax).map(order -> new Tax(
                order.getBusinessNo().replaceFirst("(\\d{3})(\\d{2})(\\d{5})", "$1-$2-$3"), order.getTaxEmail(), order.getDepositor(), order.getAmount()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminTodo> waiting() {
        return menuAccess.canRead(MENU) ? List.of(new AdminTodo("배너 광고 확인", items.countToReview(), PATH)) : List.of();
    }
}
