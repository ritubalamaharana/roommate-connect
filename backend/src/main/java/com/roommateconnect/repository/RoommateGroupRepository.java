package com.roommateconnect.repository;

import com.roommateconnect.entity.RoommateGroup;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface RoommateGroupRepository extends JpaRepository<RoommateGroup, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from RoommateGroup g where g.id = :id")
    Optional<RoommateGroup> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select g from RoommateGroup g
            where g.groupStatus = com.roommateconnect.entity.GroupStatus.OPEN
              and g.creator.accountStatus = com.roommateconnect.entity.AccountStatus.ACTIVE
              and (:city is null or g.city = :city)
              and (:locality is null or g.locality = :locality)
              and (:minBudget is null or g.budgetMax is null or g.budgetMax >= :minBudget)
              and (:maxBudget is null or g.budgetMin is null or g.budgetMin <= :maxBudget)
              and (select count(m) from GroupMember m
                   where m.group = g
                     and m.membershipStatus = com.roommateconnect.entity.MembershipStatus.ACTIVE)
                  < g.requiredMembers
            """)
    Page<RoommateGroup> search(@Param("city") String city,
                               @Param("locality") String locality,
                               @Param("minBudget") BigDecimal minBudget,
                               @Param("maxBudget") BigDecimal maxBudget,
                               Pageable pageable);
}