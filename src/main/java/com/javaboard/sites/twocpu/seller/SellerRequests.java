package com.javaboard.sites.twocpu.seller;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberLookup;
import com.javaboard.service.settings.DisplayTime;
import com.javaboard.sites.twocpu.token.TokenSellers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** 회원의 판매자 신청: 지금 어떤지, 신청과 취소. 회원 행을 잡고 바꾸므로 같은 순간의 승인·취소도 차례로 됩니다. */
@Service
public class SellerRequests {

    /** 거절한 뒤 다시 신청할 수 있을 때까지. 지나면 거절한 기록도 지웁니다({@link SellerRetention}). */
    static final int AGAIN_DAYS = 30;
    static final Duration AGAIN = Duration.ofDays(AGAIN_DAYS);

    /** 글을 쓸 수 있는 회원의 가장 낮은 레벨(이메일 인증을 기다리는 회원은 그 아래). */
    private static final int LEAST_LEVEL = 2;

    private final SellerRequestRepository requests;
    private final TokenSellers sellers;
    private final MemberLookup members;
    private final DisplayTime displayTime;

    SellerRequests(SellerRequestRepository requests, TokenSellers sellers, MemberLookup members, DisplayTime displayTime) {
        this.requests = requests;
        this.sellers = sellers;
        this.members = members;
        this.displayTime = displayTime;
    }

    public enum Step {
        /** 신청할 수 있음. */
        OPEN,
        VISITOR, WAITING, SELLER, REFUSED,
        /** 판매자에서 뺐거나, 아직 글을 쓸 수 없거나, 관리자 계정이라 신청할 수 없음. */
        NOT_ALLOWED,
        /** 판매자 그룹을 고른 장터가 없음. */
        CLOSED
    }

    /** @param day 기다리면 신청한 날, 거절했으면 다시 신청할 수 있는 날 */
    public record State(Step step, String day) {
        static State of(Step step) {
            return new State(step, null);
        }
    }

    /** @param memberId 로그인하지 않은 방문자는 {@code null} */
    @Transactional(readOnly = true)
    public State of(Long memberId) {
        if (sellers.groups().isEmpty()) {
            return State.of(Step.CLOSED);
        }
        if (memberId == null) {
            return State.of(Step.VISITOR);
        }
        if (sellers.anywhere(memberId)) {
            return State.of(Step.SELLER);
        }
        var request = requests.findById(memberId);
        var status = request.map(SellerRequest::getStatus).orElse(null);
        if (status == SellerRequest.Status.REMOVED || !allowed(memberId)) {
            return State.of(Step.NOT_ALLOWED);
        }
        if (status == SellerRequest.Status.WAITING) {
            return new State(Step.WAITING, day(request.get().getChangedAt()));
        }
        if (status == SellerRequest.Status.REFUSED && Instant.now().isBefore(request.get().getChangedAt().plus(AGAIN))) {
            return new State(Step.REFUSED, displayTime.formatDate(request.get().getChangedAt().plus(AGAIN)));
        }
        return State.of(Step.OPEN);
    }

    /** "12-31". 지난해의 것은 해도 붙입니다. */
    private String day(Instant time) {
        return displayTime.formatDayTime(time).replaceFirst(" .*$", "");
    }

    private boolean allowed(Long memberId) {
        try {
            return members.require(memberId).getMemberLevel() >= LEAST_LEVEL;
        } catch (BusinessException administrator) {
            return false;
        }
    }

    /** 신청할 수 없으면(두 번 누름, 그 사이 바뀜) 그대로 두고, 까닭은 안내 페이지가 보입니다({@link #of}). */
    @Transactional
    public void apply(Long memberId, String goods) {
        members.hold(memberId);
        if (of(memberId).step() != Step.OPEN) {
            return;
        }
        var request = requests.findById(memberId).orElseGet(() -> new SellerRequest(memberId));
        request.apply(goods);
        requests.save(request);
    }

    /** 이미 처리한 신청은 그대로입니다. */
    @Transactional
    public void cancel(Long memberId) {
        locked(memberId).filter(request -> request.getStatus() == SellerRequest.Status.WAITING).ifPresent(requests::delete);
    }

    /** 회원 행을 잡은 뒤 읽은 신청. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<SellerRequest> locked(Long memberId) {
        members.hold(memberId);
        return requests.findById(memberId);
    }
}
