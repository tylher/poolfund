package com.poolfund.circle.service;


import com.poolfund.circle.client.UserResponse;
import com.poolfund.circle.client.UserServiceClient;
import com.poolfund.circle.dto.CircleResponse;
import com.poolfund.circle.dto.CreateCircleRequest;
import com.poolfund.circle.dto.MemberResponse;
import com.poolfund.circle.enums.CircleStatus;
import com.poolfund.circle.enums.CycleType;
import com.poolfund.circle.enums.MemberStatus;
import com.poolfund.circle.exception.*;
import com.poolfund.circle.model.Circle;
import com.poolfund.circle.model.Member;
import com.poolfund.circle.repository.CircleRepository;
import com.poolfund.circle.repository.MemberRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.apache.tomcat.util.net.openssl.ciphers.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CircleService {
    private final UserServiceClient userServiceClient;
    private final CircleRepository circleRepository;
    private final MemberRepository memberRepository;


    @CircuitBreaker(name = "user", fallbackMethod = "fallbackUserCheck")
    @Retry(name = "user")
    public UserResponse validateUserExist(UUID userId){
        return userServiceClient.getUser(userId);
    }

    private UserResponse fallbackUserCheck(UUID userId, Throwable t){
        throw new CircleServiceNotAvailableException("Cannot verify user right now, please try again shortly," , t);
    }

    @Transactional
    public CircleResponse createCircle(CreateCircleRequest req, UUID ownerId){
        // validate circle owner
        validateUserExist(ownerId);

        Circle circle = new Circle();
        circle.setName(req.name());
        circle.setFrequency(req.frequency());
        circle.setContributionAmount(req.contributionAmount());
        circle.setTargetAmount(req.targetAmount());
        circle.setCycleType(req.cycleType());
        circle.setStartDate(req.startDate());
        circle.setEndDate(req.endDate());
        circle.setOwnerUserId(ownerId);

        circleRepository.save(circle);

        Integer initialPosition = circle.getCycleType() == CycleType.ROTATING ? 1 : null;
        Member ownerMembership = new Member();
        ownerMembership.setCircleId(circle.getCirceId());
        ownerMembership.setPayoutPosition(initialPosition);
        ownerMembership.setUserId(ownerId);
        memberRepository.save(ownerMembership);

        return CircleResponse.from(circle);
    }

    public MemberResponse joinCircle(UUID circleId, UUID userId){
        Circle circle = circleRepository.findById(circleId).
                orElseThrow(
                        ()-> new CircleNotfoundException(circleId)
                );

        if(memberRepository.existsByCircleIdAndUserId(circleId, userId)){
            throw new AlreadyMemberException(circleId, userId);
        }

        validateUserExist(userId);

        Integer payoutPosition = null;
        if(circle.getCycleType() == CycleType.ROTATING){
            payoutPosition = memberRepository.countByCircleId(circleId) + 1;
        }

        Member member = new Member();
        member.setCircleId(circleId);
        member.setUserId(userId);
        member.setPayoutPosition(payoutPosition);
        member.setJoinedAt(Instant.now());

        memberRepository.save(member);
        return MemberResponse.from(member);
    }

    @Transactional
    public void leaveCircle(UUID circleId, UUID userId){
        Circle circle  = circleRepository.findById(circleId).orElseThrow(
                () -> new CircleNotfoundException(circleId)
        );
        if(circle.getStatus()== CircleStatus.COMPLETED || circle.getStatus() == CircleStatus.CANCELLED  ){
            throw  new CircleNotActiveException(circleId, circle.getStatus());
        }

        if(circle.getOwnerUserId().equals(userId)){
            throw new OwnerCannotLeaveException(circleId);
        }

        Member member = memberRepository.findByUserIdAndCircleId(userId,circleId).orElseThrow(
                ()-> new MemberNotfoundException( userId,  circleId)
        );

        if(member.getMemberStatus() == MemberStatus.LEFT){
            throw new AlreadyLeftException(userId, circleId);
        }

        member.setMemberStatus(MemberStatus.LEFT);
    }
}
