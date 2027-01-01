package com.javaboard.sites.twocpu.spot;

import com.javaboard.controller.admin.AdminListPage;
import com.javaboard.controller.admin.AdminPage;
import com.javaboard.dto.member.LogPersonal;
import com.javaboard.exception.BusinessException;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.service.member.LogPersonalViewService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/** 관리자 "배너 판매": 확인할 광고, 신청과 내역, 파는 자리. */
@AdminMenu(value = SpotAdminView.MENU, label = "배너 판매", group = "배너", order = 65,
        icon = "M12 6v12m-3-2.818.879.659c1.171.879 3.07.879 4.242 0 1.172-.879 1.172-2.303 0-3.182C13.536 12.219 12.768 12 12 12c-.725 0-1.45-.22-2.003-.659-1.106-.879-1.106-2.303 0-3.182s2.9-.879 4.006 0l.415.33M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z")
@AdminPage
class SpotAdminController {

    private final SpotAdminView view;
    private final SpotAdminPlaces places;
    private final LogPersonalViewService personal;

    SpotAdminController(SpotAdminView view, SpotAdminPlaces places, LogPersonalViewService personal) {
        this.view = view;
        this.places = places;
        this.personal = personal;
    }

    @GetMapping(value = SpotAdminView.PATH, produces = MediaType.TEXT_HTML_VALUE)
    String page(@RequestParam(defaultValue = "1") int page, Model model) {
        AdminListPage.show(model, "rows", page, view::orders);
        model.addAttribute("reviews", view.reviews());
        model.addAttribute("places", places.rows());
        model.addAttribute("groups", places.groups());
        model.addAttribute("account", places.account());
        model.addAttribute("listUrl", SpotAdminView.PATH);
        return "admin/twocpu/spots";
    }

    /** 줄의 "개인정보 보기": 신청한 회원의 닉네임. 감사 로그에 남고 조회 한도에 셉니다. */
    @PostMapping(value = SpotAdminApiController.PATH + "/orders/{id}/personal", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    LogPersonal personal(@PathVariable Long id) {
        return personal.show(SpotAdminView.MENU, id, view::personal);
    }

    /** 세금계산서에 적을 사업자등록번호와 이메일. "개인정보 보기"와 똑같이 남기고 셉니다. */
    @PostMapping(value = SpotAdminApiController.PATH + "/orders/{id}/tax/view", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    SpotAdminView.Tax tax(@PathVariable Long id) {
        personal.show(SpotAdminView.MENU, id, view::taxPayer);
        return view.tax(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "신청을 찾을 수 없습니다."));
    }
}
