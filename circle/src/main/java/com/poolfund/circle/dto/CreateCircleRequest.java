package com.poolfund.circle.dto;

import com.poolfund.circle.enums.CircleFrequency;
import com.poolfund.circle.enums.CycleType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record CreateCircleRequest(
    @NotBlank(message = "circle name is required")
    @Size(max = 100, message = "circle name must be under 120 characters")
    String name,
    @NotNull(message = "Target amount is required")
    @DecimalMin(value = "1.0", message = "Target amount must be greater than zero")
    BigDecimal targetAmount,
    @NotNull(message = "Contribution amount is required")
    @DecimalMin(value = "1.0", message = "Contribution amount must be greater than zero")
    BigDecimal contributionAmount,
    @NotNull(message = "Frequency is required")
    CircleFrequency frequency,
    @NotNull(message = "Cycle type is required")
    CycleType cycleType,
    @NotNull(message = "Start date is required")
    Instant startDate,
    Instant endDate
) {
}
