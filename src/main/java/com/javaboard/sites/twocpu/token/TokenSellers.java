package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.Board;
import com.javaboard.domain.member.UserGroup;
import com.javaboard.repository.board.BoardRepository;
import com.javaboard.repository.member.UserGroupMemberRepository;
import com.javaboard.repository.member.UserGroupRepository;
import com.javaboard.dto.board.SellerGroup;
import com.javaboard.service.board.skin.SkinOptionValues;
import com.javaboard.service.market.MarketBoardSkin;
import com.javaboard.service.member.ActiveGroups;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** 누가 판매자인지: 장터 스킨 게시판이 "끌어 올릴 수 있는 회원그룹"으로 고른 그룹의 회원. */
@Component
public class TokenSellers {

    private final BoardRepository boards;
    private final MarketBoardSkin skin;
    private final ActiveGroups groups;
    private final UserGroupRepository userGroups;
    private final UserGroupMemberRepository memberships;

    TokenSellers(BoardRepository boards, MarketBoardSkin skin, ActiveGroups groups, UserGroupRepository userGroups,
                 UserGroupMemberRepository memberships) {
        this.boards = boards;
        this.skin = skin;
        this.groups = groups;
        this.userGroups = userGroups;
        this.memberships = memberships;
    }

    /** 이 장터의 판매자인지. 장터가 아닌 게시판에는 판매자가 없습니다. */
    boolean on(Board board, Long memberId) {
        var sellers = MarketBoardSkin.ID.equals(board.getSkin()) ? skin.sellerGroup(board) : null;
        return sellers != null && groups.of(memberId).stream().anyMatch(group -> group.id().equals(sellers.id()));
    }

    /** 열려 있는 장터 하나에서라도 판매자인지. */
    @Transactional(readOnly = true)
    public boolean anywhere(Long memberId) {
        return !groups.of(memberId).isEmpty() && markets().stream().anyMatch(board -> on(board, memberId));
    }

    /** 이 회원들 가운데 지금 판매자인 회원(목록 화면에서 한 번에 봄). */
    @Transactional(readOnly = true)
    public Set<Long> among(Collection<Long> memberIds) {
        return memberIds.isEmpty() ? Set.of() : groups().stream()
                .flatMap(group -> memberships.findIdsInGroup(memberIds, group.getId()).stream()).collect(Collectors.toSet());
    }

    /** 열려 있는 장터들이 고른 판매자 그룹(장터마다 다를 수 있음). 없으면 판매자를 둘 수 없습니다. */
    @Transactional(readOnly = true)
    public List<UserGroup> groups() {
        var ids = markets().stream().map(skin::sellerGroup).filter(Objects::nonNull).map(SellerGroup::id).collect(Collectors.toSet());
        return ids.isEmpty() ? List.of() : userGroups.findAllById(ids).stream().filter(UserGroup::getIsActive).toList();
    }

    /** 판매자 그룹을 고른 장터의 규칙(여럿이면 첫 게시판의 것). */
    @Transactional(readOnly = true)
    public Optional<SkinOptionValues> rules() {
        return markets().stream().filter(board -> skin.sellerGroup(board) != null).findFirst().map(skin::optionValues);
    }

    private List<Board> markets() {
        return boards.findBySkin(MarketBoardSkin.ID).stream().filter(Board::isActive).sorted(Comparator.comparing(Board::getId)).toList();
    }
}
