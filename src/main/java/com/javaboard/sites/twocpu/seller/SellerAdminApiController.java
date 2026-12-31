package com.javaboard.sites.twocpu.seller;

import com.javaboard.domain.security.AdminRoles;
import com.javaboard.dto.common.NameCheck;
import com.javaboard.security.menu.AdminMenu;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 "장터 판매자" 화면의 버튼들. {@code id}는 회원입니다. */
@AdminMenu(SellerAdminView.MENU)
@RestController
@RequestMapping("/api/admin/twocpu/sellers")
@PreAuthorize(AdminRoles.HAS_ADMIN_ROLE)
class SellerAdminApiController {

    private final SellerAdminService service;

    SellerAdminApiController(SellerAdminService service) {
        this.service = service;
    }

    record AddRequest(@NotBlank(message = "닉네임을 입력하세요.") String nickname) {
    }

    @GetMapping("/check")
    NameCheck check(@RequestParam String nickname) {
        return NameCheck.of(() -> service.requireNew(nickname));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void add(@Valid @RequestBody AddRequest request) {
        service.add(request.nickname());
    }

    @PostMapping("/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void approve(@PathVariable Long id) {
        service.approve(id);
    }

    @PostMapping("/{id}/refuse")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void refuse(@PathVariable Long id) {
        service.refuse(id);
    }

    @PostMapping("/{id}/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable Long id) {
        service.remove(id);
    }
}
