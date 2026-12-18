package com.roommateconnect.repository;

import com.roommateconnect.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByDirectKey(String directKey);

    Optional<Conversation> findByGroupId(Long groupId);

    List<Conversation> findByGroupIdIn(Collection<Long> groupIds);
}