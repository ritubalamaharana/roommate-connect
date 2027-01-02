package com.roommateconnect.service;

import com.roommateconnect.dto.ConnectionResponse;
import com.roommateconnect.entity.AccountStatus;
import com.roommateconnect.entity.ConnectionRequest;
import com.roommateconnect.entity.ConnectionStatus;
import com.roommateconnect.entity.NotificationType;
import com.roommateconnect.entity.User;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.ConflictException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.ConnectionRequestRepository;
import com.roommateconnect.repository.UserBlockRepository;
import com.roommateconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ConnectionService {

    private static final String USER_NOT_FOUND = "User not found";
    private static final String REQUEST_NOT_FOUND = "Request not found";
    private static final Pageable LIST_LIMIT = PageRequest.of(0, 100);

    private final ActiveUserService activeUserService;
    private final UserRepository userRepository;
    private final UserBlockRepository blockRepository;
    private final ConnectionRequestRepository connectionRepository;
    private final NotificationService notificationService;

    @Transactional
    public ConnectionResponse send(Long userId, Long targetId) {
        User me = activeUserService.loadActiveUser(userId);
        activeUserService.requireVerified(me);
        if (userId.equals(targetId)) {
            throw new BadRequestException("You cannot send a request to yourself");
        }

        boolean blocked = blockRepository.existsByBlockerIdAndBlockedId(userId, targetId)
                || blockRepository.existsByBlockerIdAndBlockedId(targetId, userId);
        User target = userRepository.findById(targetId)
                .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                .orElse(null);
        if (blocked || target == null) {
            throw new NotFoundException(USER_NOT_FOUND);
        }

        for (ConnectionRequest existing : connectionRepository.findBetween(userId, targetId)) {
            boolean iSentIt = existing.getSender().getId().equals(userId);
            switch (existing.getStatus()) {
                case ACCEPTED -> throw new ConflictException("You are already connected");
                case PENDING -> throw new ConflictException(iSentIt
                        ? "Request already sent"
                        : "This person already sent you a request. Accept it instead");
                case REJECTED -> {
                    if (iSentIt) {
                        throw new ConflictException("Your earlier request was declined");
                    }
                }
            }
        }

        ConnectionRequest request = new ConnectionRequest();
        request.setSender(me);
        request.setReceiver(target);
        try {
            connectionRepository.saveAndFlush(request);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Request already sent");
        }

        notificationService.create(targetId, NotificationType.CONNECTION_REQUEST,
                "New connection request", me.getFullName() + " wants to connect with you", request.getId());

        return ConnectionResponse.from(request);
    }

    @Transactional
    public ConnectionResponse respond(Long userId, Long requestId, boolean accept) {
        User me = activeUserService.loadActiveUser(userId);

        ConnectionRequest request = connectionRepository.findById(requestId)
                .filter(r -> r.getReceiver().getId().equals(userId))
                .orElseThrow(() -> new NotFoundException(REQUEST_NOT_FOUND));

        if (request.getStatus() != ConnectionStatus.PENDING) {
            throw new ConflictException("This request was already "
                    + request.getStatus().name().toLowerCase(Locale.ROOT));
        }

        request.setStatus(accept ? ConnectionStatus.ACCEPTED : ConnectionStatus.REJECTED);
        request.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
        connectionRepository.saveAndFlush(request);

        if (accept) {
            notificationService.create(request.getSender().getId(), NotificationType.CONNECTION_ACCEPTED,
                    "Connection accepted", me.getFullName() + " accepted your connection request", request.getId());
        }
        return ConnectionResponse.from(request);
    }

    @Transactional(readOnly = true)
    public List<ConnectionResponse> received(Long userId, ConnectionStatus status) {
        activeUserService.loadActiveUser(userId);
        return connectionRepository.findReceived(userId, status, LIST_LIMIT).stream()
                .map(ConnectionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ConnectionResponse> sent(Long userId, ConnectionStatus status) {
        activeUserService.loadActiveUser(userId);
        return connectionRepository.findSent(userId, status, LIST_LIMIT).stream()
                .map(ConnectionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ConnectionResponse> accepted(Long userId) {
        activeUserService.loadActiveUser(userId);
        return connectionRepository.findAccepted(userId, LIST_LIMIT).stream()
                .map(ConnectionResponse::from).toList();
    }
}