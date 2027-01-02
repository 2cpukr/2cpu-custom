package com.javaboard.sites.twocpu.spot;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.banner.PlacedBanners;
import com.javaboard.sites.twocpu.WritingMembers;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 회원이 광고를 신청하고 취소하는 일. 회원 행, 신청 행, 자리 행 순서로 잡고 바꿉니다({@link SpotLocks}). */
@Service
public class SpotOrders {

    private final SpotOrderRepository orders;
    private final SpotItemRepository items;
    private final SpotPlaces places;
    private final SpotSeats seats;
    private final SpotPictures pictures;
    private final SpotDeadline deadline;
    private final WritingMembers writing;
    private final SpotLocks locks;

    SpotOrders(SpotOrderRepository orders, SpotItemRepository items, SpotPlaces places, SpotSeats seats, SpotPictures pictures,
               SpotDeadline deadline, WritingMembers writing, SpotLocks locks) {
        this.orders = orders;
        this.items = items;
        this.places = places;
        this.seats = seats;
        this.pictures = pictures;
        this.deadline = deadline;
        this.writing = writing;
        this.locks = locks;
    }

    @Transactional(readOnly = true)
    public boolean allowed(Long memberId) {
        return writing.has(memberId);
    }

    /** 확인하거나 입금을 기다리는 신청. 회원마다 하나뿐입니다. */
    @Transactional(readOnly = true)
    public Optional<SpotOrder> open(Long memberId) {
        var now = Instant.now();
        return orders.findByUserIdAndStatusIn(memberId, List.of(SpotOrder.Status.REVIEW, SpotOrder.Status.WAITING)).stream()
                .filter(order -> order.open(now)).findFirst();
    }

    @Transactional
    public void order(Long memberId, SpotOrderForm form) {
        if (!allowed(memberId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "이 계정으로는 신청할 수 없습니다.");
        }
        locks.member(memberId); // 두 번 눌러도 신청은 하나
        if (open(memberId).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 확인하거나 입금을 기다리는 신청이 있습니다.");
        }
        var taken = seats.hold(places.selling());
        var made = new ArrayList<SpotItem>();
        long total = 0;
        for (int i = 0; i < form.getItems().size(); i++) {
            var item = item(memberId, form.getItems().get(i), "items[" + i + "].", taken);
            taken.add(item.getSpotId(), item.getStartsOn(), item.getEndsOn());
            total += item.getWon();
            made.add(item);
        }
        if (total != form.getTotal()) {
            throw new BusinessException(HttpStatus.CONFLICT, "그 사이 값이 바뀌었습니다. 화면을 새로 고쳐 주세요.");
        }
        var order = orders.save(new SpotOrder(memberId, form.getDepositor(), Math.toIntExact(total),
                form.isTax() ? form.getBusinessNo() : null, form.isTax() ? form.getTaxEmail() : null));
        made.forEach(item -> item.in(order));
        items.saveAll(made);
        if (made.stream().allMatch(item -> item.getStatus() == SpotItem.Status.APPROVED)) {
            deadline.wait(order, made);
        }
    }

    private SpotItem item(Long memberId, SpotOrderForm.Item asked, String at, SpotSeats.Taken taken) {
        var spot = taken.spot(asked.getSpotId())
                .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, at + "spotId", "지금은 팔지 않는 자리입니다."));
        if (!SpotSeats.WEEKS.contains(asked.getWeeks())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, at + "weeks", "기간을 고르세요.");
        }
        var before = asked.getAgain() == null ? null : items.findOwn(asked.getAgain(), memberId).orElse(null);
        var start = asked.getStartsOn();
        var today = seats.today();
        if (start.isBefore(today.plusDays(before == null ? SpotSeats.FIRST : SpotSeats.FIRST_AGAIN)) || start.isAfter(today.plusDays(SpotSeats.LAST))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, at + "startsOn", "시작하는 날을 다시 고르세요.");
        }
        if (!taken.free(spot, start, asked.getWeeks())) {
            throw new BusinessException(HttpStatus.CONFLICT, at + "startsOn", taken.lastDay(spot, start, asked.getWeeks())
                    .map(last -> "이 자리는 " + last + "까지만 팝니다. 기간을 줄이거나 시작하는 날을 다시 고르세요.")
                    .orElse("그 기간은 다 팔렸습니다. 시작하는 날을 다시 고르세요."));
        }
        var picture = picture(spot, asked, before, at);
        // 이미 승인해 내보낸 그대로면 다시 확인하지 않습니다.
        boolean approved = before != null && before.getStatus() == SpotItem.Status.APPROVED && before.getBannerId() != null
                && picture.equals(before.picture());
        return new SpotItem(spot.getId(), start, asked.getWeeks(), Math.multiplyExact(spot.getWeekWon(), asked.getWeeks()), picture, approved);
    }

    private PlacedBanners.Picture picture(Spot spot, SpotOrderForm.Item asked, SpotItem before, String at) {
        var link = SpotPictures.link(asked.getLinkUrl(), at + "linkUrl");
        boolean same = before != null && before.getSpotId().equals(spot.getId()) && pictures.exists(before.getImageFile());
        if (!asked.uploads() && !same) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, at + "file", "그림을 올리세요.");
        }
        return new PlacedBanners.Picture(asked.uploads() ? pictures.store(spot, asked.getFile(), at + "file") : before.getImageFile(),
                asked.getImageAlt(), link);
    }

    /** 이미 돈이 들어온 신청은 그대로입니다. */
    @Transactional
    public void cancel(Long memberId) {
        locks.member(memberId);
        open(memberId).ifPresent(found -> {
            var order = locks.order(found.getId());
            if (order.open(Instant.now())) {
                order.cancel();
            }
        });
    }
}
