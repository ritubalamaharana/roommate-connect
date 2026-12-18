package com.roommateconnect.service;

import com.roommateconnect.dto.MessageResponse;
import com.roommateconnect.dto.NotificationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

@Service
public class RealtimeService {

    private static final Logger log = LoggerFactory.getLogger(RealtimeService.class);

    private final SimpMessagingTemplate template;
    private final ObjectMapper objectMapper;

    public RealtimeService(@Lazy SimpMessagingTemplate template, ObjectMapper objectMapper) {
        this.template = template;
        this.objectMapper = objectMapper;
    }

    public void pushMessage(MessageResponse saved) {
        MessageResponse broadcast = new MessageResponse(saved.id(), saved.conversationId(), saved.senderId(),
                saved.senderName(), saved.content(), saved.sentAt(), saved.readAt(), false);
        afterCommit(() -> template.convertAndSend(
                "/topic/conversations/" + saved.conversationId(), toJson(broadcast)));
    }

    public void pushNotification(Long userId, NotificationResponse notification) {
        afterCommit(() -> template.convertAndSendToUser(
                String.valueOf(userId), "/queue/notifications", toJson(notification)));
    }

    private String toJson(Object payload) {
        return objectMapper.writeValueAsString(payload);
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    runSafely(action);
                }
            });
        } else {
            runSafely(action);
        }
    }

    private void runSafely(Runnable action) {
        try {
            action.run();
        } catch (Exception ex) {
            log.warn("Real-time push failed: {}", ex.toString());
        }
    }
}