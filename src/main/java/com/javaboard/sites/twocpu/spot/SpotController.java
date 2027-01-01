package com.javaboard.sites.twocpu.spot;

import com.javaboard.controller.site.SitePage;
import com.javaboard.dto.board.ArticleSearch;
import com.javaboard.dto.common.PageNavigation;
import com.javaboard.security.DatabaseUserPrincipal;
import com.javaboard.security.SitePublicPages;
import com.javaboard.sites.twocpu.token.SharedAccount;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * 광고센터: "광고 사기"({@code /spots}, 누구나), 신청({@code /spots/apply})과 "내 광고"({@code /spots/my}, 회원만). 보내는 것은
 * {@link SpotApiController}가 받습니다.
 */
@SitePage
public class SpotController implements SitePublicPages {

    static final String PATH = "/spots";
    static final String APPLY = PATH + "/apply";
    static final String MINE = PATH + "/my";

    private final SpotSale sale;
    private final SpotOrders orders;
    private final MySpots mySpots;
    private final SharedAccount account;

    SpotController(SpotSale sale, SpotOrders orders, MySpots mySpots, SharedAccount account) {
        this.sale = sale;
        this.orders = orders;
        this.mySpots = mySpots;
        this.account = account;
    }

    @Override
    public List<String> paths() {
        return List.of(PATH);
    }

    @GetMapping(PATH)
    public String offers(Model model) {
        model.addAttribute("offers", sale.offers());
        model.addAttribute("seats", sale.seats());
        return "spots/sale";
    }

    @GetMapping(APPLY)
    public String apply(@AuthenticationPrincipal DatabaseUserPrincipal principal, @RequestParam(name = "spot", required = false) List<Long> spots,
                        @RequestParam(required = false) Long again, Model model) {
        var member = principal.getUserId();
        if (orders.open(member).isPresent()) {
            return "redirect:" + MINE;
        }
        model.addAttribute("allowed", orders.allowed(member));
        model.addAttribute("sale", sale.form(member, spots == null ? List.of() : spots, again));
        return "spots/apply";
    }

    @GetMapping(MINE)
    public String mine(@AuthenticationPrincipal DatabaseUserPrincipal principal, @RequestParam(defaultValue = "1") int page, Model model) {
        var mine = mySpots.of(principal.getUserId(), page);
        model.addAttribute("mine", mine);
        model.addAttribute("maxBytes", sale.maxBytes());
        model.addAttribute("automatic", account.automatic());
        model.addAttribute("nav", PageNavigation.of(mine.getNumber() + 1, mine.getTotalPages()));
        model.addAttribute("noSearch", ArticleSearch.NONE);
        return "spots/my";
    }

    @PostMapping(MINE + "/cancel")
    public String cancel(@AuthenticationPrincipal DatabaseUserPrincipal principal, RedirectAttributes redirect) {
        orders.cancel(principal.getUserId());
        redirect.addFlashAttribute("spotDone", "신청을 취소했습니다.");
        return "redirect:" + MINE;
    }
}
