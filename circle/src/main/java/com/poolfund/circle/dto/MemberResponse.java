package com.poolfund.circle.dto;

import com.poolfund.circle.enums.MemberStatus;
import com.poolfund.circle.model.Member;

import java.time.Instant;
import java.util.UUID;

public record MemberResponse(
        UUID memberId,
        UUID circleId,
        UUID userId,
        Instant joinedAt,
        Integer payoutPosition,
        MemberStatus status

) {
    public static MemberResponse from(Member member){
        return new MemberResponse(member.getMemberId(),member.getCircleId(),member.getUserId(),
               member.getJoinedAt(),member.getPayoutPosition(),member.getMemberStatus());
    }
}
