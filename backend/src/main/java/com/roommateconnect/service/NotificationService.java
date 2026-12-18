package com.roommateconnect.service;

import com.roommateconnect.dto.NotificationResponse;
import com.roommateconnect.dto.PageResponse;
import com.roommateconnect.entity.Notification;
import com.roommateconnect.entity.NotificationType;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.NotificationRepository;
import com.roommateconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int MAX_PAGE_SIZE = 50;

    private final ActiveUserService activeUserService;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final RealtimeService realtimeService;

    @Transactional
    public void create(Long userId, NotificationType type, String title, String message, Long relatedId) {
        Notification notification = new Notification();
        notification.setUser(userRepository.getReferenceById(userId));
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRelatedId(relatedId);
        notificationRepository.save(notification);

        realtimeService.pushNotification(userId, NotificationResponse.from(notification));
    }

    @Transactional
    public void createMessageNotificationIfNone(Long userId, Long conversationId, String title, String message) {
        if (notificationRepository.existsByUserIdAndTypeAndRelatedIdAndSeenFalse(
                userId, NotificationType.MESSAGE, conversationId)) {
            return;
        }
        create(userId, NotificationType.MESSAGE, title, message, conversationId);
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(Long userId, boolean unreadOnly, int page, int size) {
        activeUserService.loadActiveUser(userId);
        if (page < 0 || page > 10_000) {
            throw new BadRequestException("Page must be between 0 and 10000");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Size must be between 1 and " + MAX_PAGE_SIZE);
        }

        PageRequest pageable = PageRequest.of(page, size);
        Page<Notification> result = unreadOnly
                ? notificationRepository.findByUserIdAndSeenFalseOrderByCreatedAtDescIdDesc(userId, pageable)
                : notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId, pageable);

        return PageResponse.of(result.getContent().stream().map(NotificationResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        activeUserService.loadActiveUser(userId);
        return notificationRepository.countByUserIdAndSeenFalse(userId);
    }

    @Transactional
    public NotificationResponse markRead(Long userId, Long notificationId) {
        activeUserService.loadActiveUser(userId);
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NotFoundException("Notification not found"));
        notification.setSeen(true);
        return NotificationResponse.from(notification);
    }

    @Transactional
    public int markAllRead(Long userId) {
        activeUserService.loadActiveUser(userId);
        return notificationRepository.markAllSeen(userId);
    }
}