package com.roommateconnect.repository;

import com.roommateconnect.entity.Report;
import com.roommateconnect.entity.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndReportedUserIdAndStatus(Long reporterId, Long reportedUserId, ReportStatus status);

    boolean existsByReporterIdAndPropertyIdAndStatus(Long reporterId, Long propertyId, ReportStatus status);

    long countByStatus(ReportStatus status);

    @Query("select r from Report r where (:status is null or r.status = :status)")
    Page<Report> findByOptionalStatus(@Param("status") ReportStatus status, Pageable pageable);
}