package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.security.AdminRoles;
import com.javaboard.dto.common.NameCheck;
import com.javaboard.security.menu.AdminMenu;
import jakarta.validation.Valid;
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

/** 관리자 "장터 토큰" 화면의 버튼들. */
@AdminMenu(TokenAdminView.MENU)
@RestController
@RequestMapping("/api/admin/twocpu/tokens")
@PreAuthorize(AdminRoles.HAS_ADMIN_ROLE)
class TokenAdminApiController {

    private final TokenAdminService service;

    TokenAdminApiController(TokenAdminService service) {
        this.service = service;
    }

    @GetMapping("/grants/check")
    NameCheck check(@RequestParam String nickname) {
        return NameCheck.of(() -> service.requireReceiver(nickname));
    }

    @PostMapping("/grants")
    TokenAdminService.Granted grant(@Valid @RequestBody TokenGrantRequest request) {
        return service.grant(request);
    }

    @PostMapping("/orders/{id}/confirm")
    TokenAdminService.Paid confirm(@PathVariable Long id) {
        return service.confirm(id);
    }

    @PostMapping("/orders/{id}/drop")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void drop(@PathVariable Long id) {
        service.drop(id);
    }

    @PostMapping("/deposits/{id}/assign")
    TokenAdminService.Paid assign(@PathVariable Long id, @Valid @RequestBody TokenAssignRequest request) {
        return service.assign(id, request);
    }

    @PostMapping("/tops/{id}/end")
    TokenAdminService.Paid endTop(@PathVariable Long id) {
        return service.endTop(id);
    }

    @PostMapping("/deposits/{id}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void dismiss(@PathVariable Long id) {
        service.dismiss(id);
    }
}
