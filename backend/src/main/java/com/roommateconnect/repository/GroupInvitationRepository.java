package com.roommateconnect.repository;

import com.roommateconnect.entity.GroupInvitation;
import com.roommateconnect.entity.InvitationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface GroupInvitationRepository extends JpaRepository<GroupInvitation, Long> {

    boolean existsByGroupIdAndReceiverIdAndStatus(Long groupId, Long receiverId, InvitationStatus status);

    List<GroupInvitation> findByGroupIdAndStatus(Long groupId, InvitationStatus status);

    @Query("""
            select i from GroupInvitation i join fetch i.group join fetch i.sender join fetch i.receiver
            where i.receiver.id = :userId and (:status is null or i.status = :status)
            order by i.createdAt desc, i.id desc
            """)
    List<GroupInvitation> findReceived(@Param("userId") Long userId,
                                       @Param("status") InvitationStatus status, Pageable pageable);
}