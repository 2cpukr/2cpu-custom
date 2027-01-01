package com.javaboard.sites.twocpu.spot;

import com.javaboard.domain.security.AdminRoles;
import com.javaboard.dto.common.PlainText;
import com.javaboard.security.menu.AdminMenu;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 "배너 판매" 화면의 버튼들. */
@AdminMenu(SpotAdminView.MENU)
@RestController
@RequestMapping(SpotAdminApiController.PATH)
@PreAuthorize(AdminRoles.HAS_ADMIN_ROLE)
@ResponseStatus(HttpStatus.NO_CONTENT)
class SpotAdminApiController {

    static final String PATH = "/api/admin/twocpu/spots";

    private final SpotReviews reviews;
    private final SpotPictureChanges changes;
    private final SpotPayments payments;
    private final SpotAdminService service;

    SpotAdminApiController(SpotReviews reviews, SpotPictureChanges changes, SpotPayments payments, SpotAdminService service) {
        this.reviews = reviews;
        this.changes = changes;
        this.payments = payments;
        this.service = service;
    }

    /** 회원에게 쪽지로 알릴 까닭. */
    record RefuseRequest(@PlainText @NotBlank(message = "거절하는 까닭을 입력하세요.")
                         @Size(max = SpotItem.REASON, message = "까닭은 " + SpotItem.REASON + "자까지 쓸 수 있습니다.") String reason) {
    }

    @PostMapping("/items/{id}/approve")
    void approve(@PathVariable Long id) {
        reviews.approve(id);
    }

    @PostMapping("/items/{id}/refuse")
    void refuse(@PathVariable Long id, @Valid @RequestBody RefuseRequest request) {
        reviews.refuse(id, request.reason().strip());
    }

    @PostMapping("/items/{id}/picture/approve")
    void approvePicture(@PathVariable Long id) {
        changes.approve(id);
    }

    @PostMapping("/items/{id}/picture/refuse")
    void refusePicture(@PathVariable Long id, @Valid @RequestBody RefuseRequest request) {
        changes.refuse(id, request.reason().strip());
    }

    @PostMapping("/items/{id}/stop")
    void stop(@PathVariable Long id) {
        service.stop(id);
    }

    @PostMapping("/items/{id}/refund")
    void refundSent(@PathVariable Long id) {
        service.refundSent(id);
    }

    @PostMapping("/orders/{id}/confirm")
    void confirm(@PathVariable Long id) {
        payments.confirm(id);
    }

    @PostMapping("/orders/{id}/tax")
    void issueTax(@PathVariable Long id) {
        service.issueTax(id);
    }

    @PostMapping("/places")
    void add(@Valid @RequestBody SpotRequest request) {
        service.add(request);
    }

    @PostMapping("/places/{id}")
    void change(@PathVariable Long id, @Valid @RequestBody SpotRequest request) {
        service.change(id, request);
    }
}
