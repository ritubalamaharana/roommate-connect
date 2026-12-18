package com.roommateconnect.repository;

import com.roommateconnect.entity.Message;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @Query("""
            select m from Message m join fetch m.sender
            where m.conversation.id = :conversationId
              and (:beforeId is null or m.id < :beforeId)
            order by m.id desc
            """)
    List<Message> findPage(@Param("conversationId") Long conversationId,
                           @Param("beforeId") Long beforeId, Pageable pageable);

    Optional<Message> findFirstByConversationIdOrderByIdDesc(Long conversationId);

    long countByConversationIdAndSenderIdNot(Long conversationId, Long senderId);

    long countByConversationIdAndSenderIdNotAndSentAtAfter(Long conversationId, Long senderId, LocalDateTime after);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Message m set m.readAt = :now
            where m.conversation.id = :conversationId and m.sender.id <> :userId and m.readAt is null
            """)
    int markRead(@Param("conversationId") Long conversationId,
                 @Param("userId") Long userId, @Param("now") LocalDateTime now);
}