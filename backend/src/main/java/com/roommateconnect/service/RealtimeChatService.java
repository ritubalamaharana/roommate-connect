package com.roommateconnect.service;

import com.roommateconnect.dto.MessageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RealtimeChatService {

    private final MessagingService messagingService;
    private final RealtimeService realtimeService;

    public MessageResponse send(Long userId, Long conversationId, String content) {
        MessageResponse saved = messagingService.send(userId, conversationId, content);
        realtimeService.pushMessage(saved);
        return saved;
    }
}