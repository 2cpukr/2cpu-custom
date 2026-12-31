package com.javaboard.sites.twocpu.token;

import com.javaboard.controller.FormErrors;
import com.javaboard.controller.site.SitePage;
import com.javaboard.dto.board.ArticleSearch;
import com.javaboard.dto.common.PageNavigation;
import com.javaboard.exception.BusinessException;
import com.javaboard.security.DatabaseUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 마이페이지의 "토큰": 남은 토큰과 내역({@code /my/tokens}), 토큰 사기와 입금 안내({@code /my/tokens/buy}). */
@SitePage
@RequestMapping(TokenController.PATH)
public class TokenController {

    static final String PATH = "/my/tokens";
    static final String BUY = PATH + "/buy";

    private static final String BUY_VIEW = "my/token-buy";

    private final TokenShop shop;
    private final PaySync paySync;

    TokenController(TokenShop shop, PaySync paySync) {
        this.shop = shop;
        this.paySync = paySync;
    }

    @GetMapping
    public String mine(@AuthenticationPrincipal DatabaseUserPrincipal principal, @RequestParam(defaultValue = "1") int page, Model model) {
        var mine = shop.mine(principal.getUserId(), page);
        model.addAttribute("tokens", mine);
        model.addAttribute("nav", PageNavigation.of(mine.rows().getNumber() + 1, mine.rows().getTotalPages()));
        model.addAttribute("noSearch", ArticleSearch.NONE);
        return "my/tokens";
    }

    @GetMapping("/buy")
    public String form(@AuthenticationPrincipal DatabaseUserPrincipal principal, Model model) {
        var waiting = shop.waiting(principal.getUserId());
        if (waiting.isPresent()) {
            model.addAttribute("waiting", waiting.get());
            model.addAttribute("automatic", paySync.on());
            return BUY_VIEW;
        }
        var form = new TokenBuyForm();
        model.addAttribute("buyForm", form);
        var choices = shop.choices(principal.getUserId());
        form.setTokens(choices.getFirst().tokens());
        model.addAttribute("choices", choices);
        return BUY_VIEW;
    }

    @PostMapping("/buy")
    public String order(@AuthenticationPrincipal DatabaseUserPrincipal principal,
                        @Valid @ModelAttribute("buyForm") TokenBuyForm form, BindingResult result, Model model) {
        if (!result.hasErrors()) {
            try {
                shop.order(principal.getUserId(), form.getTokens(), form.getDepositor());
                return "redirect:" + BUY;
            } catch (BusinessException e) {
                FormErrors.reject(result, e);
            }
        }
        model.addAttribute("choices", shop.choices(principal.getUserId()));
        return BUY_VIEW;
    }

    @PostMapping("/buy/cancel")
    public String cancel(@AuthenticationPrincipal DatabaseUserPrincipal principal, RedirectAttributes redirect) {
        shop.cancel(principal.getUserId());
        redirect.addFlashAttribute("tokenOrderCanceled", true);
        return "redirect:" + PATH;
    }
}
