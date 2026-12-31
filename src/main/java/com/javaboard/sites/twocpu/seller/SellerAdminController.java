package com.javaboard.sites.twocpu.seller;

import com.javaboard.controller.admin.AdminListPage;
import com.javaboard.controller.admin.AdminPage;
import com.javaboard.dto.member.LogPersonal;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.service.member.LogPersonalViewService;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/** 관리자 "장터 판매자": 판매자 신청과 지금 판매자들. */
@AdminMenu(value = SellerAdminView.MENU, label = "장터 판매자", group = "회원", order = 36,
        icon = "M13.5 21v-7.5a.75.75 0 0 1 .75-.75h3a.75.75 0 0 1 .75.75V21m-4.5 0H2.36m11.14 0H18m0 0h3.64m-1.39 0V9.349M3.75 21V9.349m0 0a3.001 3.001 0 0 0 3.75-.615A2.993 2.993 0 0 0 9.75 9.75c.896 0 1.7-.393 2.25-1.016a2.993 2.993 0 0 0 2.25 1.016c.896 0 1.7-.393 2.25-1.015a3.001 3.001 0 0 0 3.75.614m-16.5 0a3.004 3.004 0 0 1-.621-4.72l1.189-1.19A1.5 1.5 0 0 1 5.378 3h13.243a1.5 1.5 0 0 1 1.06.44l1.19 1.189a3 3 0 0 1-.621 4.72M6.75 18h3.75a.75.75 0 0 0 .75-.75V13.5a.75.75 0 0 0-.75-.75H6.75a.75.75 0 0 0-.75.75v3.75c0 .414.336.75.75.75Z")
@AdminPage
class SellerAdminController {

    private final SellerAdminView view;
    private final LogPersonalViewService personal;

    SellerAdminController(SellerAdminView view, LogPersonalViewService personal) {
        this.view = view;
        this.personal = personal;
    }

    @GetMapping(value = SellerAdminView.PATH, produces = MediaType.TEXT_HTML_VALUE)
    String page(@RequestParam(defaultValue = "1") int page, Model model) {
        AdminListPage.show(model, "rows", page, view::sellers);
        model.addAttribute("requests", view.requests());
        model.addAttribute("closed", view.open() ? null : SellerAdminView.NO_GROUP);
        model.addAttribute("listUrl", SellerAdminView.PATH);
        return "admin/twocpu/sellers";
    }

    /** 줄의 "개인정보 보기": 회원의 닉네임. 감사 로그에 남고 조회 한도에 셉니다. */
    @PostMapping(value = "/api/admin/twocpu/sellers/{id}/personal", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    LogPersonal personal(@PathVariable Long id) {
        return personal.show(SellerAdminView.MENU, id, view::personal);
    }
}
