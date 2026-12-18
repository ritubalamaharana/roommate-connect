package com.roommateconnect.repository;

import com.roommateconnect.entity.Conversation;
import com.roommateconnect.entity.ConversationMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConversationMemberRepository extends JpaRepository<ConversationMember, Long> {

    Optional<ConversationMember> findByConversationIdAndUserId(Long conversationId, Long userId);

    @Query("select m from ConversationMember m join fetch m.user where m.conversation.id = :conversationId")
    List<ConversationMember> findByConversationIdWithUsers(@Param("conversationId") Long conversationId);

    @Query("""
            select m.conversation from ConversationMember m
            where m.user.id = :userId
              and m.conversation.conversationType = com.roommateconnect.entity.ConversationType.DIRECT
            """)
    List<Conversation> findDirectConversationsOf(@Param("userId") Long userId);
}