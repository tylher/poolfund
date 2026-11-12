package com.poolfund.circle.model;

import com.poolfund.circle.enums.CircleFrequency;
import com.poolfund.circle.enums.CircleStatus;
import com.poolfund.circle.enums.CycleType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "circles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Circle {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID circeId;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "cycle_type", nullable = false, length = 20)
    private CycleType cycleType;

    @Column(name = "target_amount",nullable = false, precision =14, scale = 2)
    private BigDecimal targetAmount;

    @Column(name = "contribution_amount",nullable = false, precision =14, scale = 2)
    private BigDecimal contributionAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CircleStatus status = CircleStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CircleFrequency frequency;

    @Column(nullable = false, name = "owner_user_id")
    private UUID ownerUserId;

    @Column(nullable = false, name = "start_date")
    private Instant startDate;

    @Column(name = "end_date", nullable = false)
    private Instant endDate;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;



}
