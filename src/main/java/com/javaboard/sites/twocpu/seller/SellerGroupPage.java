package com.javaboard.sites.twocpu.seller;

import com.javaboard.domain.board.Board;
import com.javaboard.domain.member.UserGroup;
import com.javaboard.dto.member.MemberGroupView;
import com.javaboard.repository.common.EntityChanges;
import com.javaboard.service.common.KeptValue;
import com.javaboard.service.member.MemberGroupPage;
import com.javaboard.sites.twocpu.token.TokenSellers;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** 로그인 상자와 내 정보의 판매자 그룹 이름을 판매자 안내로 잇습니다. 모든 화면에서 불리므로 어느 그룹인지 기억해 둡니다. */
@Component
class SellerGroupPage implements MemberGroupPage {

    private final TokenSellers sellers;
    private final KeptValue<Set<Long>> groups;

    SellerGroupPage(TokenSellers sellers, EntityChanges changes, @Value("${javaboard.board.settings-cache-ttl:60s}") Duration ttl) {
        this.sellers = sellers;
        this.groups = new KeptValue<>(ttl);
        changes.onChange(List.of(Board.class, UserGroup.class), groups::clear);
    }

    @Override
    public Optional<String> path(MemberGroupView group) {
        var ids = groups.get(() -> sellers.groups().stream().map(UserGroup::getId).collect(Collectors.toUnmodifiableSet()));
        return ids.contains(group.id()) ? Optional.of(SellerController.PATH) : Optional.empty();
    }
}
