package com.poolfund.circle.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "circles")
public class Circle {
    @Id
    private UUID circeId;

    private CycleType cycleType;

    private BigDecimal targetAmount;

    private BigDecimal contributionAmount;

    private CycleStatus status;

    private CycleFrequency frequency;

    private UUID ownerUserId;


}
