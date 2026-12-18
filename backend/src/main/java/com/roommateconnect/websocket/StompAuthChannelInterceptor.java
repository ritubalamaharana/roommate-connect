package com.roommateconnect.websocket;

import com.roommateconnect.service.ActiveUserService;
import com.roommateconnect.service.MessagingService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final Pattern CONVERSATION_TOPIC = Pattern.compile("^/topic/conversations/(\\d+)$");
    private static final Set<String> USER_QUEUES = Set.of("/user/queue/notifications", "/user/queue/errors");

    private final JwtDecoder jwtDecoder;
    private final ActiveUserService activeUserService;
    private final MessagingService messagingService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        switch (accessor.getCommand()) {
            case CONNECT -> authenticate(accessor);
            case SUBSCRIBE -> authorizeSubscribe(accessor);
            case SEND -> authorizeSend(accessor);
            default -> {
            }
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessagingException("Authentication required");
        }

        Long userId;
        try {
            Jwt jwt = jwtDecoder.decode(header.substring(7).trim());
            userId = Long.valueOf(jwt.getSubject());
            activeUserService.loadActiveUser(userId);
        } catch (RuntimeException ex) {
            throw new MessagingException("Authentication failed");
        }
        accessor.setUser(new StompUser(String.valueOf(userId)));
    }

    private void authorizeSubscribe(StompHeaderAccessor accessor) {
        Principal user = requireUser(accessor);
        String destination = accessor.getDestination();
        if (destination == null) {
            throw new MessagingException("Subscription not allowed");
        }

        if (USER_QUEUES.contains(destination)) {
            return;
        }

        Matcher matcher = CONVERSATION_TOPIC.matcher(destination);
        if (matcher.matches()) {
            try {
                messagingService.messages(Long.valueOf(user.getName()), Long.valueOf(matcher.group(1)), null, 1);
            } catch (RuntimeException ex) {
                throw new MessagingException("Not allowed to subscribe here");
            }
            return;
        }
        throw new MessagingException("Subscription not allowed");
    }

    private void authorizeSend(StompHeaderAccessor accessor) {
        requireUser(accessor);
        if (!"/app/chat.send".equals(accessor.getDestination())) {
            throw new MessagingException("Sending to this destination is not allowed");
        }
    }

    private Principal requireUser(StompHeaderAccessor accessor) {
        Principal user = accessor.getUser();
        if (user == null) {
            throw new MessagingException("Authentication required");
        }
        return user;
    }
}