package com.javaboard.sites.twocpu.spot;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.service.banner.BannerGroupAdminService;
import com.javaboard.service.banner.PlacedBanners;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자가 파는 자리를 정하고, 광고를 내리고, 세금계산서를 발행했다고 적는 일. 환불과 발행은 관리자가 직접 합니다. */
@Service
public class SpotAdminService {

    private final SpotRepository spots;
    private final BannerGroupAdminService groups;
    private final SpotLocks locks;
    private final SpotSeats seats;
    private final PlacedBanners banners;
    private final SpotNotices notices;
    private final AuditRecorder auditRecorder;

    SpotAdminService(SpotRepository spots, BannerGroupAdminService groups, SpotLocks locks, SpotSeats seats, PlacedBanners banners,
                     SpotNotices notices, AuditRecorder auditRecorder) {
        this.spots = spots;
        this.groups = groups;
        this.locks = locks;
        this.seats = seats;
        this.banners = banners;
        this.notices = notices;
        this.auditRecorder = auditRecorder;
    }

    @Transactional
    public void add(SpotRequest request) {
        requireGroup(request);
        var spot = spots.save(new Spot(request.groupId(), request.name().strip(), request.width(), request.height(),
                request.weekWon(), request.seats(), request.open()));
        audit(SpotAuditAction.TWOCPU_SPOT_PLACE_ADD, spot.getId());
    }

    /** 이미 신청했거나 나오고 있는 광고는 그대로입니다. */
    @Transactional
    public void change(Long id, SpotRequest request) {
        requireGroup(request);
        spots.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "자리를 찾을 수 없습니다."))
                .change(request.groupId(), request.name().strip(), request.width(), request.height(), request.weekWon(), request.seats(), request.open());
        audit(SpotAuditAction.TWOCPU_SPOT_PLACE_CHANGE, id);
    }

    private void requireGroup(SpotRequest request) {
        if (groups.findAll().stream().noneMatch(group -> group.id().equals(request.groupId()))) {
            throw new BusinessException(HttpStatus.CONFLICT, "groupId", "배너 그룹을 다시 고르세요.");
        }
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

    @Transactional
    public void issueTax(Long orderId) {
        var order = locks.order(orderId);
        if (order.getStatus() != SpotOrder.Status.PAID || !order.wantsTax() || order.getTaxIssuedAt() != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "발행할 세금계산서가 없습니다.");
        }
        order.issueTax();
        audit(SpotAuditAction.TWOCPU_SPOT_TAX, orderId);
    }

    private void audit(SpotAuditAction action, Long id) {
        auditRecorder.recordAdminAction(action, String.valueOf(id), null);
    }
}
