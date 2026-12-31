package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.Board;
import com.javaboard.repository.board.BoardRepository;
import com.javaboard.service.market.MarketBoardSkin;
import com.javaboard.service.member.ActiveGroups;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 누가 판매자인지: 장터 스킨 게시판이 "다시 올릴 수 있는 회원그룹"으로 고른 그룹의 회원. */
@Component
class TokenSellers {

    private final BoardRepository boards;
    private final MarketBoardSkin skin;
    private final ActiveGroups groups;

    TokenSellers(BoardRepository boards, MarketBoardSkin skin, ActiveGroups groups) {
        this.boards = boards;
        this.skin = skin;
        this.groups = groups;
    }

    /** 이 장터의 판매자인지. 장터가 아닌 게시판에는 판매자가 없습니다. */
    boolean on(Board board, Long memberId) {
        var sellers = MarketBoardSkin.ID.equals(board.getSkin()) ? skin.sellerGroup(board) : null;
        return sellers != null && groups.of(memberId).stream().anyMatch(group -> group.id().equals(sellers.id()));
    }

    /** 열려 있는 장터 하나에서라도 판매자인지. */
    @Transactional(readOnly = true)
    boolean anywhere(Long memberId) {
        return !groups.of(memberId).isEmpty() && boards.findBySkin(MarketBoardSkin.ID).stream()
                .anyMatch(board -> board.isActive() && on(board, memberId));
    }
}
