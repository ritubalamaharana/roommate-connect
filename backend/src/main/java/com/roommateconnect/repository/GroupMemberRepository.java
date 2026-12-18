package com.roommateconnect.repository;

import com.roommateconnect.entity.GroupMember;
import com.roommateconnect.entity.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    @Query("""
            select m from GroupMember m join fetch m.user
            where m.group.id = :groupId
              and m.membershipStatus = com.roommateconnect.entity.MembershipStatus.ACTIVE
            order by m.joinedAt asc, m.id asc
            """)
    List<GroupMember> findActiveMembers(@Param("groupId") Long groupId);

    Optional<GroupMember> findByGroupIdAndUserId(Long groupId, Long userId);

    long countByGroupIdAndMembershipStatus(Long groupId, MembershipStatus status);

    boolean existsByGroupIdAndUserIdAndMembershipStatus(Long groupId, Long userId, MembershipStatus status);

    @Query("""
            select m.group.id, count(m) from GroupMember m
            where m.group.id in :groupIds
              and m.membershipStatus = com.roommateconnect.entity.MembershipStatus.ACTIVE
            group by m.group.id
            """)
    List<Object[]> countActiveByGroupIds(@Param("groupIds") Collection<Long> groupIds);

    @Query("""
            select m.group.id from GroupMember m
            where m.user.id = :userId
              and m.membershipStatus = com.roommateconnect.entity.MembershipStatus.ACTIVE
            """)
    List<Long> findActiveGroupIds(@Param("userId") Long userId);
}