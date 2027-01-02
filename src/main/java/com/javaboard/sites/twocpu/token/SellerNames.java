package com.javaboard.sites.twocpu.token;

import com.javaboard.service.member.MemberDisplayNames;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 관리자 "장터 토큰"에 보일 회원 이름. 지금 판매자는 사업자라 닉네임을 그대로 보이고, 판매자가 아닌(그만둔) 회원은 가려 "개인정보 보기"로 엽니다.
 */
@Component
class SellerNames {

    private final MemberDisplayNames names;
    private final TokenSellers sellers;

    SellerNames(MemberDisplayNames names, TokenSellers sellers) {
        this.names = names;
        this.sellers = sellers;
    }

    /** 이 회원들의 이름(한 번에 읽음). */
    @Transactional(readOnly = true)
    public Shown of(Collection<Long> memberIds) {
        var ids = memberIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        return new Shown(names, names.of(ids), sellers.among(ids));
    }

    record Shown(MemberDisplayNames names, Map<Long, String> known, Set<Long> sellers) {

        String name(Long memberId) {
            return sellers.contains(memberId) ? MemberDisplayNames.nameOf(known, memberId) : names.shownNameOf(known, memberId);
        }

        /** 가려서 "개인정보 보기"가 필요한지. */
        boolean masks(Long memberId) {
            return !sellers.contains(memberId) && names.masks(known, memberId);
        }
    }
}
