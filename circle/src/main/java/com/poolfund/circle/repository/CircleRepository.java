package com.poolfund.circle.repository;

import com.poolfund.circle.model.Circle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CircleRepository extends JpaRepository<Circle, UUID> {
}
