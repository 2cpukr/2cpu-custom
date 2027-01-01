package com.javaboard.sites.twocpu.spot;

import com.javaboard.dto.common.PageNavigation;
import com.javaboard.dto.common.ItemDayStats;
import com.javaboard.service.banner.BannerImageStore;
import com.javaboard.service.banner.BannerStatsQueryService;
import com.javaboard.service.settings.DisplayTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 광고센터의 "내 광고": 기다리는 신청과, 산 광고마다 상태와 노출, 클릭. */
@Service
public class MySpots {

    private static final int PAGE_SIZE = 10;

    private final SpotOrderRepository orders;
    private final SpotItemRepository items;
    private final SpotPlaces places;
    private final SpotSeats seats;
    private final SpotPictures pictures;
    private final SpotHidden hidden;
    private final BannerStatsQueryService stats;
    private final SpotSettings settings;
    private final DisplayTime displayTime;

    MySpots(SpotOrderRepository orders, SpotItemRepository items, SpotPlaces places, SpotSeats seats, SpotPictures pictures,
            SpotHidden hidden, BannerStatsQueryService stats, SpotSettings settings, DisplayTime displayTime) {
        this.orders = orders;
        this.items = items;
        this.places = places;
        this.seats = seats;
        this.pictures = pictures;
        this.hidden = hidden;
        this.stats = stats;
        this.settings = settings;
        this.displayTime = displayTime;
    }

    /** @param tone 색: 기다림 {@code wait}, 나오는 중 {@code good}, 그 밖은 {@code null} */
    public record State(String name, String tone) {
    }

    /** @param url 그림이 지워졌으면 {@code null} */
    public record Picture(String url, String alt, int width, int height) {
    }

    /** 신청에 든 광고 한 줄. {@code said}는 확인 결과. */
    public record Line(Picture picture, String name, String period, int won, String said) {
    }

    public record Pay(int amount, String account, String depositor, String until) {
    }

    /** 아직 돈을 내지 않은 신청. */
    public record Order(State state, List<Line> lines, Pay pay, boolean open) {
    }

    public record Counts(long impressions, long average, long clicks, String rate, List<ItemDayStats> days) {
    }

    /** 산 광고 하나. {@code note}는 지금 안 나오거나, 바꿀 그림을 확인하는 중이거나 돌려받을 돈이 있을 때의 말. */
    public record Ad(Long id, State state, Picture picture, String name, String period, String linkUrl, String sizes, Counts counts, String note,
                     boolean changeable, boolean again) {
    }

    /** 신청 하나에서 나온 것: 기다리는 신청이거나, 산 광고들. */
    public record Group(Order order, List<Ad> ads) {
    }

    @Transactional(readOnly = true)
    public Page<Group> of(Long memberId, int page) {
        var found = page(memberId, PageNavigation.index(page));
        if (found.getTotalPages() > 0 && found.getNumber() >= found.getTotalPages()) {
            found = page(memberId, found.getTotalPages() - 1);
        }
        var byOrder = items.findByOrderIdInOrderByIdAsc(found.map(SpotOrder::getId).toList()).stream()
                .collect(Collectors.groupingBy(SpotItem::getOrderId));
        Map<Long, SpotPlaces.Place> byId = found.isEmpty() ? Map.of()
                : places.all().stream().collect(Collectors.toMap(place -> place.spot().getId(), Function.identity()));
        var unseen = hidden.of(byOrder.values().stream().flatMap(List::stream).toList());
        boolean selling = settings.selling() && found.stream().noneMatch(order -> order.open(Instant.now()));
        return found.map(order -> {
            var own = byOrder.getOrDefault(order.getId(), List.of());
            return order.getStatus() == SpotOrder.Status.PAID
                    ? new Group(null, own.stream().filter(item -> item.getBannerId() != null).map(item -> ad(item, byId.get(item.getSpotId()), unseen.containsKey(item.getId()), selling)).toList())
                    : new Group(order(order, own, byId), List.of());
        });
    }

    private Page<SpotOrder> page(Long memberId, int index) {
        return orders.findByUserIdAndStatusNotOrderByIdDesc(memberId, SpotOrder.Status.CANCELED, PageRequest.of(index, PAGE_SIZE));
    }

    private Order order(SpotOrder order, List<SpotItem> own, Map<Long, SpotPlaces.Place> byId) {
        var now = Instant.now();
        boolean waiting = order.getStatus() == SpotOrder.Status.WAITING && order.open(now);
        var state = waiting ? new State("입금 기다림", "wait") : switch (order.getStatus()) {
            case REVIEW -> new State("확인 중", "wait");
            case REFUSED -> new State("승인 안 됨", null);
            default -> new State("입금 기한 지남", null);
        };
        return new Order(state, own.stream().map(item -> new Line(picture(item, byId.get(item.getSpotId()).spot()), byId.get(item.getSpotId()).spot().getName(),
                SpotNotices.period(item.getStartsOn(), item.getEndsOn()), item.getWon(), said(item))).toList(),
                waiting ? new Pay(order.getAmount(), settings.account(), order.getDepositor(), displayTime.lastDay(order.getExpiresAt())) : null,
                order.open(now));
    }

    private static String said(SpotItem item) {
        return item.getStatus() == SpotItem.Status.REFUSED ? "승인 안 됨: " + item.getRefuseReason() : null;
    }

    private Ad ad(SpotItem item, SpotPlaces.Place place, boolean unseen, boolean selling) {
        var today = seats.today();
        boolean live = item.live(today);
        boolean started = !today.isBefore(item.getStartsOn());
        var state = item.getStatus() == SpotItem.Status.STOPPED ? new State("내림", null)
                : !live ? new State("끝남", null) : unseen ? new State("잠시 안 나옴", "wait") : started ? new State("게시 중", "good") : new State("시작 전", "wait");
        var note = unseen ? "사이트 사정으로 잠시 나오지 않고 있습니다." : item.nextPicture() != null ? "바꿀 그림을 확인하고 있습니다. 그때까지 지금 그림이 나옵니다."
                : item.getRefund() != null && item.getRefund() > 0 ? SpotNotices.won(item.getRefund()) + (item.refundDue() ? "을 돌려드립니다." : "을 돌려드렸습니다.") : null;
        return new Ad(item.getId(), state, picture(item, place.spot()), place.spot().getName(),
                SpotNotices.period(item.getStartsOn(), item.getEndsOn()), item.getLinkUrl(),
                SpotPictures.sizes(place.spot()), started ? counts(item, today) : null, note,
                live && item.nextPicture() == null, selling && place.selling());
    }

    private Counts counts(SpotItem item, LocalDate today) {
        var last = item.getStoppedOn() != null ? item.getStoppedOn() : item.getEndsOn().isBefore(today) ? item.getEndsOn() : today;
        return stats.one(item.getBannerId(), item.getStartsOn(), last, null).map(shown -> {
            var total = shown.total();
            int days = Math.max(1, shown.days().size());
            return new Counts(total.impressions(), Math.round((double) total.impressions() / days), total.clicks(), total.clickRate(), shown.days());
        }).orElse(null);
    }

    private Picture picture(SpotItem item, Spot spot) {
        return new Picture(pictures.exists(item.getImageFile()) ? BannerImageStore.url(item.getImageFile()) : null, item.getImageAlt(),
                spot.getWidth(), spot.getHeight());
    }
}
