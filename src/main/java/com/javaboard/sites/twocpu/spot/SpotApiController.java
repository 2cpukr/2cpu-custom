package com.javaboard.sites.twocpu.spot;

import com.javaboard.security.DatabaseUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 광고센터의 화면이 그 자리에서 보내는 것(그림 파일이 함께 가고, 잘못은 칸마다 알림). */
@RestController
class SpotApiController {

    private final SpotOrders orders;
    private final SpotPictureChanges changes;

    SpotApiController(SpotOrders orders, SpotPictureChanges changes) {
        this.orders = orders;
        this.changes = changes;
    }

    @PostMapping(value = SpotController.APPLY, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void order(@AuthenticationPrincipal DatabaseUserPrincipal principal, @Valid @ModelAttribute SpotOrderForm form) {
        orders.order(principal.getUserId(), form);
    }

    @PostMapping(value = SpotController.MINE + "/{id}/picture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void change(@AuthenticationPrincipal DatabaseUserPrincipal principal, @PathVariable Long id, @Valid @ModelAttribute SpotPictureForm form) {
        changes.ask(principal.getUserId(), id, form);
    }
}
