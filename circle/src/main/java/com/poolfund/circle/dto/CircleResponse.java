package com.poolfund.circle.dto;

import com.poolfund.circle.enums.CircleFrequency;
import com.poolfund.circle.enums.CircleStatus;
import com.poolfund.circle.enums.CycleType;
import com.poolfund.circle.model.Circle;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CircleResponse(
        UUID circleId,
        String name,
        BigDecimal targetAmount,
        BigDecimal contributionAmount,
        CycleType cycleType,
        CircleFrequency frequency,
        UUID ownerUserId,
        Instant startDate,
        Instant endDate,
        CircleStatus status
) {
    public static CircleResponse from(Circle circle){
        return new CircleResponse(circle.getCirceId(),circle.getName(),circle.getTargetAmount(),circle.getContributionAmount(),
            circle.getCycleType(), circle.getFrequency(), circle.getOwnerUserId(), circle.getStartDate(), circle.getEndDate(), circle.getStatus()
        );
    }
}
