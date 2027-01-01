package com.javaboard.sites.twocpu.spot;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.service.banner.PlacedBanners;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 돈을 낸 광고의 그림 바꾸기: 회원이 올리면 관리자가 승인할 때까지 지금 그림이 나옵니다. */
@Service
public class SpotPictureChanges {

    private final SpotItemRepository items;
    private final SpotRepository spots;
    private final SpotLocks locks;
    private final SpotSeats seats;
    private final SpotPictures pictures;
    private final PlacedBanners banners;
    private final SpotNotices notices;
    private final AuditRecorder auditRecorder;

    SpotPictureChanges(SpotItemRepository items, SpotRepository spots, SpotLocks locks, SpotSeats seats, SpotPictures pictures,
                       PlacedBanners banners, SpotNotices notices, AuditRecorder auditRecorder) {
        this.items = items;
        this.spots = spots;
        this.locks = locks;
        this.seats = seats;
        this.pictures = pictures;
        this.banners = banners;
        this.notices = notices;
        this.auditRecorder = auditRecorder;
    }

    @Transactional
    public void ask(Long memberId, Long itemId, SpotPictureForm form) {
        items.findOwn(itemId, memberId).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "광고를 찾을 수 없습니다."));
        var item = locks.item(itemId).item();
        if (!item.live(seats.today())) {
            throw new BusinessException(HttpStatus.CONFLICT, "끝났거나 내린 광고입니다.");
        }
        if (item.nextPicture() != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "바꿀 그림을 이미 확인하고 있습니다.");
        }
        var link = SpotPictures.link(form.getLinkUrl(), "linkUrl");
        var file = form.uploads() ? pictures.store(spots.findById(item.getSpotId()).orElseThrow(), form.getFile(), "file") : item.getImageFile();
        var picture = new PlacedBanners.Picture(file, form.getImageAlt(), link);
        if (picture.equals(item.picture())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "바꾼 것이 없습니다.");
        }
        item.ask(picture);
    }

    @Transactional
    public void approve(Long itemId) {
        var held = asked(itemId);
        var item = held.item();
        if (!banners.change(item.getBannerId(), item.nextPicture())) {
            throw new BusinessException(HttpStatus.CONFLICT, "배너 관리에서 지운 배너입니다.");
        }
        item.show(item.nextPicture());
        item.ask(null);
        notices.pictureChanged(held.order(), item);
        audit(SpotAuditAction.TWOCPU_SPOT_PICTURE_APPROVE, itemId);
    }

    @Transactional
    public void refuse(Long itemId, String reason) {
        var held = asked(itemId);
        held.item().ask(null);
        notices.pictureRefused(held.order(), held.item(), reason);
        audit(SpotAuditAction.TWOCPU_SPOT_PICTURE_REFUSE, itemId);
    }

    private SpotLocks.Held asked(Long itemId) {
        var held = locks.item(itemId);
        if (held.item().nextPicture() == null) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 처리한 그림입니다.");
        }
        return held;
    }

    private void audit(SpotAuditAction action, Long itemId) {
        auditRecorder.recordAdminAction(action, String.valueOf(itemId), null);
    }
}
