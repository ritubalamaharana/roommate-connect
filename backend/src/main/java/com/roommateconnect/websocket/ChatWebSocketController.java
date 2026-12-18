package com.roommateconnect.websocket;

import com.roommateconnect.exception.ApiException;
import com.roommateconnect.service.RealtimeChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

    private final RealtimeChatService chatService;

    @MessageMapping("/chat.send")
    public void send(@Header(value = "conversationId", required = false) String conversationId,
                     @Payload String content,
                     Principal principal) {
        Long conversationIdValue;
        try {
            conversationIdValue = Long.valueOf(conversationId == null ? "" : conversationId.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("A valid conversationId header is required");
        }
        chatService.send(Long.valueOf(principal.getName()), conversationIdValue, content);
    }

    @MessageExceptionHandler
    @SendToUser("/queue/errors")
    public String handleError(Exception ex) {
        if (ex instanceof ApiException || ex instanceof IllegalArgumentException) {
            return ex.getMessage();
        }
        return "Could not send the message";
    }
}