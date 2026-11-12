package com.poolfund.circle.repository;

import com.poolfund.circle.enums.MemberStatus;
import com.poolfund.circle.model.Member;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MemberRepository extends JpaRepository<Member, UUID> {
    boolean existsByCircleIdAndUserId(UUID circleId, UUID userId);
    int countByCircleId(UUID circleId);
    List<Member> findByCircleIdOrderByPayoutPositionAsc(UUID circle);
    Optional<Member> findFirstByCircleIdAndStatusAndPayoutPositionGreaterThanOrderByPayoutPositionAsc(
            UUID circleId, MemberStatus status , Integer afterPosition);
    Optional<Member> findByUserIdAndCircleId(UUID userId, UUID circleId);
}
