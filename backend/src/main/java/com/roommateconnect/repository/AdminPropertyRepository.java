package com.roommateconnect.repository;

import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.VerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminPropertyRepository extends JpaRepository<Property, Long> {

    @Query("""
            select p from Property p
            where p.deletedAt is null and (:status is null or p.verificationStatus = :status)
            """)
    Page<Property> adminSearch(@Param("status") VerificationStatus status, Pageable pageable);

    long countByDeletedAtIsNull();

    long countByDeletedAtIsNullAndVerificationStatus(VerificationStatus status);
}