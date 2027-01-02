package com.roommateconnect.service;

import com.roommateconnect.dto.ConversationResponse;
import com.roommateconnect.dto.MessageResponse;
import com.roommateconnect.dto.StartConversationRequest;
import com.roommateconnect.entity.AccountStatus;
import com.roommateconnect.entity.Conversation;
import com.roommateconnect.entity.ConversationMember;
import com.roommateconnect.entity.ConversationType;
import com.roommateconnect.entity.MembershipStatus;
import com.roommateconnect.entity.Message;
import com.roommateconnect.entity.RoommateGroup;
import com.roommateconnect.entity.User;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.ConflictException;
import com.roommateconnect.exception.ForbiddenException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.ConnectionRequestRepository;
import com.roommateconnect.repository.ConversationMemberRepository;
import com.roommateconnect.repository.ConversationRepository;
import com.roommateconnect.repository.GroupMemberRepository;
import com.roommateconnect.repository.MessageRepository;
import com.roommateconnect.repository.RoommateGroupRepository;
import com.roommateconnect.repository.UserBlockRepository;
import com.roommateconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MessagingService {

    private static final String NOT_FOUND = "Conversation not found";
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_LENGTH = 2000;

    private final ActiveUserService activeUserService;
    private final UserRepository userRepository;
    private final UserBlockRepository blockRepository;
    private final ConnectionRequestRepository connectionRepository;
    private final RoommateGroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository memberRepository;
    private final MessageRepository messageRepository;
    private final NotificationService notificationService;

    private record Access(Conversation conversation, ConversationMember member) {
    }

    @Transactional
    public ConversationResponse start(Long userId, StartConversationRequest request) {
        User me = activeUserService.loadActiveUser(userId);

        boolean hasUser = request.userId() != null;
        boolean hasGroup = request.groupId() != null;
        if (hasUser == hasGroup) {
            throw new BadRequestException("Provide either userId or groupId");
        }

        Conversation conversation = hasUser ? startDirect(me, request.userId()) : startGroup(me, request.groupId());
        return toResponse(conversation, userId);
    }

    private Conversation startDirect(User me, Long targetId) {
        if (me.getId().equals(targetId)) {
            throw new BadRequestException("You cannot message yourself");
        }

        boolean blocked = blockRepository.existsByBlockerIdAndBlockedId(me.getId(), targetId)
                || blockRepository.existsByBlockerIdAndBlockedId(targetId, me.getId());
        User target = userRepository.findById(targetId)
                .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                .orElse(null);
        if (blocked || target == null) {
            throw new NotFoundException("User not found");
        }
        if (connectionRepository.countAcceptedBetween(me.getId(), targetId) == 0) {
            throw new ForbiddenException("You can only message people you are connected with");
        }

        String key = Math.min(me.getId(), targetId) + "_" + Math.max(me.getId(), targetId);
        Conversation existing = conversationRepository.findByDirectKey(key).orElse(null);
        if (existing != null) {
            return existing;
        }

        Conversation conversation = new Conversation();
        conversation.setConversationType(ConversationType.DIRECT);
        conversation.setDirectKey(key);
        try {
            conversationRepository.saveAndFlush(conversation);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Conversation was created at the same moment. Please try again");
        }
        ensureMember(conversation, me);
        ensureMember(conversation, target);
        return conversation;
    }

    private Conversation startGroup(User me, Long groupId) {
        if (groupRepository.findById(groupId).isEmpty() || !isActiveGroupMember(groupId, me.getId())) {
            throw new NotFoundException(NOT_FOUND);
        }

        Conversation conversation = conversationRepository.findByGroupId(groupId).orElse(null);
        if (conversation == null) {
            conversation = new Conversation();
            conversation.setConversationType(ConversationType.GROUP);
            conversation.setGroupId(groupId);
            try {
                conversationRepository.saveAndFlush(conversation);
            } catch (DataIntegrityViolationException ex) {
                throw new ConflictException("Conversation was created at the same moment. Please try again");
            }
        }
        ensureMember(conversation, me);
        return conversation;
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> list(Long userId) {
        activeUserService.loadActiveUser(userId);

        List<Conversation> all = new ArrayList<>(memberRepository.findDirectConversationsOf(userId));
        List<Long> groupIds = groupMemberRepository.findActiveGroupIds(userId);
        if (!groupIds.isEmpty()) {
            all.addAll(conversationRepository.findByGroupIdIn(groupIds));
        }

        Comparator<Conversation> newestFirst = Comparator
                .comparing(Conversation::getLastMessageAt,
                        Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
                .thenComparing(Conversation::getId, Comparator.<Long>reverseOrder());

        return all.stream().sorted(newestFirst).limit(100).map(c -> toResponse(c, userId)).toList();
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> messages(Long userId, Long conversationId, Long beforeId, int size) {
        User me = activeUserService.loadActiveUser(userId);
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Size must be between 1 and " + MAX_PAGE_SIZE);
        }
        requireAccess(conversationId, me, false);

        List<Message> page = new ArrayList<>(
                messageRepository.findPage(conversationId, beforeId, PageRequest.of(0, size)));
        Collections.reverse(page);
        return page.stream().map(m -> MessageResponse.from(m, userId)).toList();
    }

    @Transactional
    public MessageResponse send(Long userId, Long conversationId, String rawContent) {
        User me = activeUserService.loadActiveUser(userId);
        activeUserService.requireVerified(me);
        Access access = requireAccess(conversationId, me, true);
        Conversation conversation = access.conversation();

        String content = rawContent == null ? "" : rawContent.trim();
        if (content.isEmpty()) {
            throw new BadRequestException("Message cannot be empty");
        }
        if (content.length() > MAX_LENGTH) {
            throw new BadRequestException("Message must be at most " + MAX_LENGTH + " characters");
        }

        List<User> recipients = otherParticipants(conversation, me);
        if (conversation.getConversationType() == ConversationType.DIRECT) {
            for (User other : recipients) {
                boolean blocked = blockRepository.existsByBlockerIdAndBlockedId(userId, other.getId())
                        || blockRepository.existsByBlockerIdAndBlockedId(other.getId(), userId);
                if (blocked || other.getAccountStatus() != AccountStatus.ACTIVE) {
                    throw new ForbiddenException("You cannot message this user");
                }
            }
        }

        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(me);
        message.setContent(content);
        messageRepository.saveAndFlush(message);

        conversation.setLastMessageAt(message.getSentAt());
        conversationRepository.save(conversation);

        for (User other : recipients) {
            if (other.getAccountStatus() == AccountStatus.ACTIVE) {
                notificationService.createMessageNotificationIfNone(other.getId(), conversationId,
                        "New message", "You have a new message from " + me.getFullName());
            }
        }

        return MessageResponse.from(message, userId);
    }

    @Transactional
    public void markRead(Long userId, Long conversationId) {
        User me = activeUserService.loadActiveUser(userId);
        Access access = requireAccess(conversationId, me, true);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        access.member().setLastReadAt(now);
        messageRepository.markRead(conversationId, userId, now);
    }

    private Access requireAccess(Long conversationId, User me, boolean forWrite) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));

        if (conversation.getConversationType() == ConversationType.DIRECT) {
            ConversationMember member = memberRepository.findByConversationIdAndUserId(conversationId, me.getId())
                    .orElseThrow(() -> new NotFoundException(NOT_FOUND));
            return new Access(conversation, member);
        }

        if (conversation.getGroupId() == null || !isActiveGroupMember(conversation.getGroupId(), me.getId())) {
            throw new NotFoundException(NOT_FOUND);
        }
        ConversationMember member = forWrite
                ? ensureMember(conversation, me)
                : memberRepository.findByConversationIdAndUserId(conversationId, me.getId()).orElse(null);
        return new Access(conversation, member);
    }

    private boolean isActiveGroupMember(Long groupId, Long userId) {
        return groupMemberRepository.existsByGroupIdAndUserIdAndMembershipStatus(
                groupId, userId, MembershipStatus.ACTIVE);
    }

    private ConversationMember ensureMember(Conversation conversation, User user) {
        return memberRepository.findByConversationIdAndUserId(conversation.getId(), user.getId()).orElseGet(() -> {
            ConversationMember created = new ConversationMember();
            created.setConversation(conversation);
            created.setUser(user);
            return memberRepository.saveAndFlush(created);
        });
    }

    private List<User> otherParticipants(Conversation conversation, User me) {
        if (conversation.getConversationType() == ConversationType.DIRECT) {
            return memberRepository.findByConversationIdWithUsers(conversation.getId()).stream()
                    .map(ConversationMember::getUser)
                    .filter(u -> !u.getId().equals(me.getId()))
                    .toList();
        }
        return groupMemberRepository.findActiveMembers(conversation.getGroupId()).stream()
                .map(m -> m.getUser())
                .filter(u -> !u.getId().equals(me.getId()))
                .toList();
    }

    private ConversationResponse toResponse(Conversation c, Long userId) {
        String title;
        Long otherUserId = null;

        if (c.getConversationType() == ConversationType.DIRECT) {
            User other = memberRepository.findByConversationIdWithUsers(c.getId()).stream()
                    .map(ConversationMember::getUser)
                    .filter(u -> !u.getId().equals(userId))
                    .findFirst().orElse(null);
            title = other == null ? "Conversation" : other.getFullName();
            otherUserId = other == null ? null : other.getId();
        } else {
            title = groupRepository.findById(c.getGroupId()).map(RoommateGroup::getGroupName).orElse("Group chat");
        }

        MessageResponse last = messageRepository.findFirstByConversationIdOrderByIdDesc(c.getId())
                .map(m -> MessageResponse.from(m, userId)).orElse(null);

        LocalDateTime lastRead = memberRepository.findByConversationIdAndUserId(c.getId(), userId)
                .map(ConversationMember::getLastReadAt).orElse(null);
        long unread = lastRead == null
                ? messageRepository.countByConversationIdAndSenderIdNot(c.getId(), userId)
                : messageRepository.countByConversationIdAndSenderIdNotAndSentAtAfter(c.getId(), userId, lastRead);

        return new ConversationResponse(c.getId(), c.getConversationType(), title, c.getGroupId(),
                otherUserId, last, c.getLastMessageAt(), unread);
    }
}