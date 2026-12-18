package com.roommateconnect.repository;

import com.roommateconnect.entity.VisitRequest;
import com.roommateconnect.entity.VisitStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface VisitStatsRepository extends JpaRepository<VisitRequest, Long> {

    long countByOwnerId(Long ownerId);

    long countByOwnerIdAndStatus(Long ownerId, VisitStatus status);

    long countByOwnerIdAndStatusAndProposedDateTimeAfter(Long ownerId, VisitStatus status, LocalDateTime after);
}