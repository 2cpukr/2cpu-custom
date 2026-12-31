package com.javaboard.sites.twocpu.seller;

import com.javaboard.domain.member.User;
import com.javaboard.domain.member.UserGroup;
import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.service.member.MemberAdminService;
import com.javaboard.service.member.MemberLookup;
import com.javaboard.service.message.MessageService;
import com.javaboard.sites.twocpu.token.TokenSellers;
import com.javaboard.sites.twocpu.token.TokenSettings;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 관리자가 "장터 판매자"에서 하는 일: 신청 승인·거절, 판매자 넣기·빼기. 모두 업무와 같은 트랜잭션에서 감사 로그에 남기고
 * ({@link SellerAuditAction}), 신청의 결과는 사이트가 보내는 쪽지로 알립니다.
 */
@Service
public class SellerAdminService {

    private final SellerRequestRepository requests;
    private final SellerRequests applying;
    private final TokenSellers sellers;
    private final TokenSettings tokens;
    private final MemberLookup members;
    private final MemberAdminService memberGroups;
    private final MessageService messages;
    private final AuditRecorder auditRecorder;

    SellerAdminService(SellerRequestRepository requests, SellerRequests applying, TokenSellers sellers, TokenSettings tokens,
                       MemberLookup members, MemberAdminService memberGroups, MessageService messages, AuditRecorder auditRecorder) {
        this.requests = requests;
        this.applying = applying;
        this.sellers = sellers;
        this.tokens = tokens;
        this.members = members;
        this.memberGroups = memberGroups;
        this.messages = messages;
        this.auditRecorder = auditRecorder;
    }

    @Transactional
    public void approve(Long memberId) {
        var request = waiting(memberId);
        memberGroups.updateGroups(memberId, groups(), List.of());
        request.end(SellerRequest.Status.APPROVED);
        messages.sendFromSite(memberId, "장터 판매자가 되었습니다", "판매자 신청이 승인되었습니다. 이제 장터에 올린 글을 끌어 올릴 수 있습니다."
                + (tokens.selling() ? "\n\n글값은 포인트나 토큰으로 냅니다. 토큰은 마이페이지의 \"토큰\"에서 \"토큰 사기\"로 신청한 뒤 안내하는 계좌로"
                + " 입금하면 들어옵니다." : ""), null);
        audit(SellerAuditAction.TWOCPU_SELLER_APPROVE, memberId);
    }

    @Transactional
    public void refuse(Long memberId) {
        waiting(memberId).end(SellerRequest.Status.REFUSED);
        messages.sendFromSite(memberId, "판매자 신청이 승인되지 않았습니다",
                SellerRequests.AGAIN_DAYS + "일 뒤에 다시 신청할 수 있습니다.", null);
        audit(SellerAuditAction.TWOCPU_SELLER_REFUSE, memberId);
    }

    private SellerRequest waiting(Long memberId) {
        return applying.locked(memberId).filter(request -> request.getStatus() == SellerRequest.Status.WAITING)
                .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "이미 처리했거나 취소한 신청입니다."));
    }

    /** 판매자로 넣을 수 없는 닉네임이면 거절합니다. */
    @Transactional(readOnly = true)
    public User requireNew(String nickname) {
        var found = members.byNickname(nickname.strip())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "nickname", MemberLookup.NOBODY));
        var member = members.requireChangeable(found.getId());
        if (sellers.anywhere(member.getId())) {
            throw new BusinessException(HttpStatus.CONFLICT, "nickname", "이미 판매자입니다.");
        }
        return member;
    }

    /** 신청 없이 넣습니다. 뺐던 회원도 다시 됩니다. */
    @Transactional
    public void add(String nickname) {
        var memberId = requireNew(nickname).getId();
        var request = applying.locked(memberId);
        memberGroups.updateGroups(memberId, groups(), List.of());
        request.ifPresent(requests::delete);
        audit(SellerAuditAction.TWOCPU_SELLER_ADD, memberId);
    }

    @Transactional
    public void remove(Long memberId) {
        var request = applying.locked(memberId).orElseGet(() -> new SellerRequest(memberId));
        if (!sellers.anywhere(memberId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 판매자가 아닙니다.");
        }
        memberGroups.updateGroups(memberId, List.of(), groups());
        request.end(SellerRequest.Status.REMOVED);
        requests.save(request);
        audit(SellerAuditAction.TWOCPU_SELLER_REMOVE, memberId);
    }

    /** 열려 있는 장터들의 판매자 그룹 모두. */
    private List<String> groups() {
        var codes = sellers.groups().stream().map(UserGroup::getCode).toList();
        if (codes.isEmpty()) {
            throw new BusinessException(HttpStatus.CONFLICT, SellerAdminView.NO_GROUP);
        }
        return codes;
    }

    private void audit(SellerAuditAction action, Long memberId) {
        auditRecorder.recordAdminAction(action, String.valueOf(memberId), null);
    }
}
