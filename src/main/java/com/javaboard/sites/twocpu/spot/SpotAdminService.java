package com.javaboard.sites.twocpu.spot;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.service.banner.BannerGroupAdminService;
import com.javaboard.service.banner.PlacedBanners;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** 관리자가 광고 상품을 정하고, 광고를 내리고, 돈을 돌려주거나 세금계산서를 발행했다고 적는 일. 돈을 보내는 것과 발행은 관리자가 직접 합니다. */
@Service
public class SpotAdminService {

    private final SpotRepository spots;
    private final SpotItemRepository items;
    private final BannerGroupAdminService groups;
    private final SpotLocks locks;
    private final SpotSeats seats;
    private final PlacedBanners banners;
    private final SpotNotices notices;
    private final AuditRecorder auditRecorder;

    SpotAdminService(SpotRepository spots, SpotItemRepository items, BannerGroupAdminService groups, SpotLocks locks, SpotSeats seats, PlacedBanners banners,
                     SpotNotices notices, AuditRecorder auditRecorder) {
        this.spots = spots;
        this.items = items;
        this.groups = groups;
        this.locks = locks;
        this.seats = seats;
        this.banners = banners;
        this.notices = notices;
        this.auditRecorder = auditRecorder;
    }

    @Transactional
    public void add(SpotRequest request) {
        requireFreeGroup(request.groupId());
        var spot = spots.save(new Spot(request.groupId(), request.name().strip(), request.width(), request.height(),
                request.weekWon(), request.seats(), request.open()));
        audit(SpotAuditAction.TWOCPU_SPOT_PLACE_ADD, spot.getId());
    }

    /** 이미 신청했거나 나오고 있는 광고는 그대로입니다. 그런 광고가 있으면 배너 그룹은 바꾸지 않습니다. */
    @Transactional
    public void change(Long id, SpotRequest request) {
        var spot = spots.lock(List.of(id)).stream().findFirst()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
        if (!spot.getGroupId().equals(request.groupId())) {
            if (!items.findTaken(List.of(id), seats.today(), Instant.now(), 0L).isEmpty()) {
                throw new BusinessException(HttpStatus.CONFLICT, "groupId", "팔린 광고가 있어 배너 그룹을 바꿀 수 없습니다. 상품을 새로 더하세요.");
            }
            requireFreeGroup(request.groupId());
        }
        spot.change(request.groupId(), request.name().strip(), request.width(), request.height(), request.weekWon(), request.seats(), request.open());
        audit(SpotAuditAction.TWOCPU_SPOT_PLACE_CHANGE, id);
    }

    /** 같은 그룹을 두 번 팔면 "몇 개까지"를 넘겨 팔게 됩니다. */
    private void requireFreeGroup(Long groupId) {
        if (groups.findAll().stream().noneMatch(group -> group.id().equals(groupId))) {
            throw new BusinessException(HttpStatus.CONFLICT, "groupId", "배너 그룹을 다시 고르세요.");
        }
        spots.findFirstByGroupIdOrderById(groupId).ifPresent(spot -> {
            throw new BusinessException(HttpStatus.CONFLICT, "groupId", "\"" + spot.getName() + "\" 상품이 이미 그 배너 그룹을 팝니다.");
        });
    }

    /** 광고를 지금 내립니다. 돌려줄 돈을 적어 두고 회원에게 알립니다. */
    @Transactional
    public void stop(Long itemId) {
        var held = locks.item(itemId);
        if (!held.item().live(seats.today())) {
            throw new BusinessException(HttpStatus.CONFLICT, "끝났거나 이미 내린 광고입니다.");
        }
        held.item().stop(seats.today());
        banners.takeDown(held.item().getBannerId());
        notices.stopped(held.order(), held.item());
        audit(SpotAuditAction.TWOCPU_SPOT_STOP, itemId);
    }

    /** 내린 광고의 돈을 관리자가 돌려보냈습니다. */
    @Transactional
    public void refundSent(Long itemId) {
        var item = locks.item(itemId).item();
        if (!item.refundDue()) {
            throw new BusinessException(HttpStatus.CONFLICT, "돌려줄 돈이 없거나 이미 보냈습니다.");
        }
        item.refundSent();
        audit(SpotAuditAction.TWOCPU_SPOT_REFUND, itemId);
    }

    @Transactional
    public void issueTax(Long orderId) {
        var order = locks.order(orderId);
        int kept = Math.toIntExact(order.getAmount() - items.sumRefunds(orderId));
        if (!order.taxDue(kept)) {
            throw new BusinessException(HttpStatus.CONFLICT, "발행할 세금계산서가 없습니다.");
        }
        order.issueTax(kept);
        audit(SpotAuditAction.TWOCPU_SPOT_TAX, orderId);
    }

    private void audit(SpotAuditAction action, Long id) {
        auditRecorder.recordAdminAction(action, String.valueOf(id), null);
    }
}
