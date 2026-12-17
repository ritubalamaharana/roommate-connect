package com.roommateconnect.repository;

import com.roommateconnect.entity.ConnectionRequest;
import com.roommateconnect.entity.ConnectionStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ConnectionRequestRepository extends JpaRepository<ConnectionRequest, Long> {

    @Query("""
            select c from ConnectionRequest c
            where (c.sender.id = :a and c.receiver.id = :b) or (c.sender.id = :b and c.receiver.id = :a)
            """)
    List<ConnectionRequest> findBetween(@Param("a") Long a, @Param("b") Long b);

    @Query("""
            select c from ConnectionRequest c join fetch c.sender join fetch c.receiver
            where c.receiver.id = :userId and (:status is null or c.status = :status)
            order by c.createdAt desc, c.id desc
            """)
    List<ConnectionRequest> findReceived(@Param("userId") Long userId,
                                         @Param("status") ConnectionStatus status, Pageable pageable);

    @Query("""
            select c from ConnectionRequest c join fetch c.sender join fetch c.receiver
            where c.sender.id = :userId and (:status is null or c.status = :status)
            order by c.createdAt desc, c.id desc
            """)
    List<ConnectionRequest> findSent(@Param("userId") Long userId,
                                     @Param("status") ConnectionStatus status, Pageable pageable);

    @Query("""
            select c from ConnectionRequest c join fetch c.sender join fetch c.receiver
            where c.status = com.roommateconnect.entity.ConnectionStatus.ACCEPTED
              and (c.sender.id = :userId or c.receiver.id = :userId)
            order by c.respondedAt desc, c.id desc
            """)
    List<ConnectionRequest> findAccepted(@Param("userId") Long userId, Pageable pageable);

    @Query("""
            select case when c.sender.id = :userId then c.receiver.id else c.sender.id end
            from ConnectionRequest c
            where c.sender.id = :userId or c.receiver.id = :userId
            """)
    List<Long> findRelatedUserIds(@Param("userId") Long userId);

    @Query("""
            select count(c) from ConnectionRequest c
            where c.status = com.roommateconnect.entity.ConnectionStatus.ACCEPTED
              and ((c.sender.id = :a and c.receiver.id = :b) or (c.sender.id = :b and c.receiver.id = :a))
            """)
    long countAcceptedBetween(@Param("a") Long a, @Param("b") Long b);
}