package com.javaboard.sites.twocpu;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberLookup;
import org.springframework.stereotype.Component;

/** 판매자나 광고를 신청할 수 있는 회원: 글을 쓸 수 있는 레벨이고 관리자 계정이 아님. */
@Component
public class WritingMembers {

    /** 글을 쓸 수 있는 회원의 가장 낮은 레벨(이메일 인증을 기다리는 회원은 그 아래). */
    private static final int LEAST_LEVEL = 2;

    private final MemberLookup members;

    WritingMembers(MemberLookup members) {
        this.members = members;
    }

    public boolean has(Long memberId) {
        try {
            return members.require(memberId).getMemberLevel() >= LEAST_LEVEL;
        } catch (BusinessException administrator) {
            return false;
        }
    }
}
