package com.javaboard.sites.twocpu.seller;

import com.javaboard.domain.member.UserGroup;
import com.javaboard.dto.member.LogPersonal;
import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.service.admin.dashboard.AdminTodo;
import com.javaboard.service.admin.dashboard.AdminTodoSource;
import com.javaboard.service.market.MarketBoardSkin;
import com.javaboard.service.member.MemberDisplayNames;
import com.javaboard.service.settings.DisplayTime;
import com.javaboard.sites.twocpu.token.TokenRefunds;
import com.javaboard.sites.twocpu.token.TokenSellers;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** 관리자 "장터 판매자" 화면에 보이는 것과 대시보드의 할 일. 회원의 닉네임은 가리고 "개인정보 보기"로 엽니다. */
@Component
@Order(31)
class SellerAdminView implements AdminTodoSource {

    static final String MENU = "twocpu-sellers";
    static final String PATH = "/admin/" + MENU;
    static final String NO_GROUP = "장터 게시판의 스킨 설정에서 \"끌어 올릴 수 있는 회원그룹\"을 고르면 판매자를 받을 수 있습니다.";

    private static final int PAGE_SIZE = 20;
    private static final int MOST = 100;

    private final SellerRequestRepository requests;
    private final TokenSellers sellers;
    private final TokenRefunds refunds;
    private final MemberDisplayNames names;
    private final DisplayTime displayTime;
    private final AdminMenuAccess menuAccess;

    SellerAdminView(SellerRequestRepository requests, TokenSellers sellers, TokenRefunds refunds, MemberDisplayNames names,
                    DisplayTime displayTime, AdminMenuAccess menuAccess) {
        this.requests = requests;
        this.sellers = sellers;
        this.refunds = refunds;
        this.names = names;
        this.displayTime = displayTime;
        this.menuAccess = menuAccess;
    }

    record RequestRow(Long id, String time, String member, boolean named, String goods, String joined, long posts, long reports) {
    }

    record Requests(long total, List<RequestRow> rows) {
    }

    record SellerRow(Long id, String member, boolean named, String since, String how, long tokens, long refund) {
    }

    @Transactional(readOnly = true)
    public Requests requests() {
        var waiting = requests.findWaiting(Limit.of(MOST));
        if (waiting.isEmpty()) {
            return new Requests(0, List.of());
        }
        var ids = waiting.stream().map(SellerRequestRepository.Waiting::userId).toList();
        var members = names.of(ids);
        var posts = counts(requests.countPosts(ids, MarketBoardSkin.ID));
        var reports = counts(requests.countReports(ids));
        return new Requests(waiting.size() < MOST ? waiting.size() : requests.countWaiting(),
                waiting.stream().map(row -> new RequestRow(row.userId(), displayTime.formatDayTime(row.appliedAt()),
                        names.shownNameOf(members, row.userId()), names.masks(members, row.userId()), row.goods(), displayTime.formatDate(row.joinedAt()),
                        posts.getOrDefault(row.userId(), 0L), reports.getOrDefault(row.userId(), 0L))).toList());
    }

    private static Map<Long, Long> counts(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
    }

    @Transactional(readOnly = true)
    public Page<SellerRow> sellers(int page) {
        var at = PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE);
        var groups = sellers.groups().stream().map(UserGroup::getId).toList();
        if (groups.isEmpty()) {
            return Page.empty(at);
        }
        var found = requests.findSellers(groups, at);
        var ids = found.map(SellerRequestRepository.Seller::userId).toList();
        var members = names.of(ids);
        var left = refunds.of(ids);
        var approved = requests.findAllById(ids).stream().filter(request -> request.getStatus() == SellerRequest.Status.APPROVED)
                .map(SellerRequest::getUserId).collect(Collectors.toSet());
        return found.map(seller -> {
            var tokens = left.getOrDefault(seller.userId(), TokenRefunds.Left.NONE);
            return new SellerRow(seller.userId(), names.shownNameOf(members, seller.userId()), names.masks(members, seller.userId()),
                    displayTime.formatDayTime(seller.since()), approved.contains(seller.userId()) ? "신청 승인" : "관리자가 넣음",
                    tokens.tokens(), tokens.won());
        });
    }

    @Transactional(readOnly = true)
    public boolean open() {
        return !sellers.groups().isEmpty();
    }

    /** 이 화면에 있는 회원(기다리는 신청이나 판매자)만. */
    @Transactional(readOnly = true)
    public Optional<LogPersonal> personal(long memberId) {
        boolean here = requests.findById(memberId).filter(request -> request.getStatus() == SellerRequest.Status.WAITING).isPresent()
                || sellers.anywhere(memberId);
        return here ? Optional.of(LogPersonal.named(memberId, names.known(memberId), null)) : Optional.empty();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminTodo> waiting() {
        return menuAccess.canRead(MENU) ? List.of(new AdminTodo("장터 판매자 신청", requests.countWaiting(), PATH)) : List.of();
    }
}
