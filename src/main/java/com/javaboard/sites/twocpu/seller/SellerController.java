package com.javaboard.sites.twocpu.seller;

import com.javaboard.controller.site.AnalyticsPage;
import com.javaboard.controller.site.SitePage;
import com.javaboard.security.DatabaseUserPrincipal;
import com.javaboard.security.SitePublicPages;
import com.javaboard.sites.twocpu.token.TokenSettings;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.List;

/** "판매자 안내"({@code /seller}): 누구나 읽고, 로그인한 회원은 그 자리에서 신청하거나 취소합니다. */
@SitePage
@AnalyticsPage
public class SellerController implements SitePublicPages {

    static final String PATH = "/seller";

    private static final String VIEW = "seller";

    private final SellerRequests requests;
    private final SellerGuide guide;
    private final TokenSettings tokens;

    SellerController(SellerRequests requests, SellerGuide guide, TokenSettings tokens) {
        this.requests = requests;
        this.guide = guide;
        this.tokens = tokens;
    }

    @Override
    public List<String> paths() {
        return List.of(PATH);
    }

    @GetMapping(PATH)
    public String guide(@AuthenticationPrincipal DatabaseUserPrincipal principal, Model model) {
        model.addAttribute("sellerForm", new SellerForm());
        return show(principal, model);
    }

    private String show(DatabaseUserPrincipal principal, Model model) {
        model.addAttribute("sections", guide.sections());
        model.addAttribute("state", requests.of(principal == null ? null : principal.getUserId()));
        model.addAttribute("tokensSold", tokens.selling());
        return VIEW;
    }

    @PostMapping(PATH)
    public String apply(@AuthenticationPrincipal DatabaseUserPrincipal principal,
                        @Valid @ModelAttribute("sellerForm") SellerForm form, BindingResult result, Model model) {
        if (!result.hasErrors()) {
            requests.apply(principal.getUserId(), form.getGoods());
            return "redirect:" + PATH;
        }
        return show(principal, model);
    }

    @PostMapping(PATH + "/cancel")
    public String cancel(@AuthenticationPrincipal DatabaseUserPrincipal principal) {
        requests.cancel(principal.getUserId());
        return "redirect:" + PATH;
    }
}
