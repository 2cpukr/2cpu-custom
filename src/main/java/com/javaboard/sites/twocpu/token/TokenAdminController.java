package com.javaboard.sites.twocpu.token;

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

/** 관리자 "장터 토큰": 확인할 입금, 지금 광고, 신청과 내역, 토큰 주기·빼기. */
@AdminMenu(value = TokenAdminView.MENU, label = "장터 토큰", group = "회원", order = 37,
        icon = "M12 6v12m-3-2.818.879.659c1.171.879 3.07.879 4.242 0 1.172-.879 1.172-2.303 0-3.182C13.536 12.219 12.768 12 12 12c-.725 0-1.45-.22-2.003-.659-1.106-.879-1.106-2.303 0-3.182s2.9-.879 4.006 0l.415.33M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z")
@AdminPage
class TokenAdminController {

    private final TokenAdminView view;
    private final TokenSettings settings;
    private final PaySync paySync;
    private final LogPersonalViewService personal;
    private final TopAdminView tops;

    TokenAdminController(TokenAdminView view, TokenSettings settings, PaySync paySync, LogPersonalViewService personal,
                         TopAdminView tops) {
        this.tops = tops;
        this.view = view;
        this.settings = settings;
        this.paySync = paySync;
        this.personal = personal;
    }

    @GetMapping(value = TokenAdminView.PATH, produces = MediaType.TEXT_HTML_VALUE)
    String page(@RequestParam(defaultValue = "1") int page, Model model) {
        AdminListPage.show(model, "rows", page, view::orders);
        model.addAttribute("unmatched", view.unmatched());
        model.addAttribute("tops", tops.rows());
        model.addAttribute("topSlots", settings.topSlots());
        model.addAttribute("topAlone", settings.topWeek());
        model.addAttribute("topShared", settings.topShared());
        model.addAttribute("topDiscount", settings.topDiscount());
        model.addAttribute("selling", settings.selling());
        model.addAttribute("automatic", paySync.on());
        model.addAttribute("listUrl", TokenAdminView.PATH);
        return "admin/twocpu/tokens";
    }

    /** 줄의 "개인정보 보기": 회원의 닉네임. 감사 로그에 남고 조회 한도에 셉니다. */
    @PostMapping(value = "/api/admin/twocpu/tokens/orders/{id}/personal", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    LogPersonal personal(@PathVariable Long id) {
        return personal.show(TokenAdminView.MENU, id, view::personal);
    }
}
