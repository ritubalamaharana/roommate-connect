package com.roommateconnect.repository;

import com.roommateconnect.entity.UserProfile;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {

    Optional<UserProfile> findByUserId(Long userId);

    @Query("""
            select p from UserProfile p join fetch p.user u
            where u.id <> :userId
              and u.accountStatus = com.roommateconnect.entity.AccountStatus.ACTIVE
              and p.showInRecommendations = true
              and p.profileVisibility = com.roommateconnect.entity.ProfileVisibility.MEMBERS
              and p.occupation is not null
              and p.preferredCity is not null
              and p.monthlyBudgetMin is not null
              and p.monthlyBudgetMax is not null
              and p.moveInDate is not null
              and p.accommodationType is not null
            order by p.updatedAt desc
            """)
    List<UserProfile> findRecommendationCandidates(@Param("userId") Long userId, Pageable pageable);
}