package com.roommateconnect.repository;

import com.roommateconnect.entity.VisitRequest;
import com.roommateconnect.entity.VisitStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface VisitRequestRepository extends JpaRepository<VisitRequest, Long> {

    boolean existsByPropertyIdAndRequesterIdAndStatusIn(Long propertyId, Long requesterId,
                                                        Collection<VisitStatus> statuses);

    @Query("""
            select v from VisitRequest v
            join fetch v.property join fetch v.requester join fetch v.owner
            where v.id = :id
            """)
    Optional<VisitRequest> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            select v from VisitRequest v
            join fetch v.property join fetch v.requester join fetch v.owner
            where ((:asRequester = true and v.requester.id = :userId)
                   or (:asOwner = true and v.owner.id = :userId))
              and (:status is null or v.status = :status)
            order by v.proposedDateTime desc, v.id desc
            """)
    List<VisitRequest> findMine(@Param("userId") Long userId,
                                @Param("asRequester") boolean asRequester,
                                @Param("asOwner") boolean asOwner,
                                @Param("status") VisitStatus status,
                                Pageable pageable);
}