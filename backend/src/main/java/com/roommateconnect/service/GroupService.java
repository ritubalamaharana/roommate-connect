package com.roommateconnect.service;

import com.roommateconnect.dto.GroupRequest;
import com.roommateconnect.dto.GroupResponse;
import com.roommateconnect.dto.GroupSummary;
import com.roommateconnect.dto.InvitationResponse;
import com.roommateconnect.dto.PageResponse;
import com.roommateconnect.entity.AccountStatus;
import com.roommateconnect.entity.GroupInvitation;
import com.roommateconnect.entity.GroupMember;
import com.roommateconnect.entity.GroupStatus;
import com.roommateconnect.entity.InvitationStatus;
import com.roommateconnect.entity.MembershipStatus;
import com.roommateconnect.entity.NotificationType;
import com.roommateconnect.entity.RoommateGroup;
import com.roommateconnect.entity.User;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.ConflictException;
import com.roommateconnect.exception.ForbiddenException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.ConnectionRequestRepository;
import com.roommateconnect.repository.GroupInvitationRepository;
import com.roommateconnect.repository.GroupMemberRepository;
import com.roommateconnect.repository.RoommateGroupRepository;
import com.roommateconnect.repository.UserBlockRepository;
import com.roommateconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class GroupService {

    private static final String NOT_FOUND = "Group not found";
    private static final String USER_NOT_FOUND = "User not found";
    private static final int MAX_PAGE_SIZE = 50;
    private static final Pageable LIST_LIMIT = PageRequest.of(0, 100);

    private final ActiveUserService activeUserService;
    private final UserRepository userRepository;
    private final UserBlockRepository blockRepository;
    private final ConnectionRequestRepository connectionRepository;
    private final RoommateGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupInvitationRepository invitationRepository;
    private final NotificationService notificationService;

    @Transactional
    public GroupResponse create(Long userId, GroupRequest request) {
        User me = activeUserService.loadActiveUser(userId);
        validate(request);

        RoommateGroup group = new RoommateGroup();
        group.setCreator(me);
        apply(group, request);
        groupRepository.saveAndFlush(group);

        GroupMember creatorMembership = new GroupMember();
        creatorMembership.setGroup(group);
        creatorMembership.setUser(me);
        memberRepository.saveAndFlush(creatorMembership);

        return GroupResponse.of(group, memberRepository.findActiveMembers(group.getId()), userId);
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> mine(Long userId) {
        activeUserService.loadActiveUser(userId);
        return groupRepository.findAllById(memberRepository.findActiveGroupIds(userId)).stream()
                .map(g -> GroupResponse.of(g, memberRepository.findActiveMembers(g.getId()), userId))
                .toList();
    }

    @Transactional(readOnly = true)
    public GroupResponse get(Long viewerId, Long groupId) {
        activeUserService.loadActiveUser(viewerId);
        RoommateGroup group = findGroup(groupId);
        if (!canView(group, viewerId)) {
            throw new NotFoundException(NOT_FOUND);
        }
        return GroupResponse.of(group, memberRepository.findActiveMembers(groupId), viewerId);
    }

    @Transactional
    public GroupResponse update(Long userId, Long groupId, GroupRequest request) {
        activeUserService.loadActiveUser(userId);
        RoommateGroup group = findGroup(groupId);
        requireCreator(group, userId);
        if (group.getGroupStatus() == GroupStatus.CLOSED) {
            throw new ConflictException("This group is closed");
        }
        validate(request);

        List<GroupMember> members = memberRepository.findActiveMembers(groupId);
        if (request.requiredMembers() < members.size()) {
            throw new BadRequestException(
                    "Required members cannot be less than the current " + members.size() + " members");
        }

        apply(group, request);
        groupRepository.saveAndFlush(group);
        return GroupResponse.of(group, members, userId);
    }

    @Transactional(readOnly = true)
    public PageResponse<GroupSummary> search(Long userId, String city, String locality,
                                             BigDecimal minBudget, BigDecimal maxBudget, int page, int size) {
        activeUserService.loadActiveUser(userId);
        if (page < 0 || page > 10_000) {
            throw new BadRequestException("Page must be between 0 and 10000");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (minBudget != null && maxBudget != null && minBudget.compareTo(maxBudget) > 0) {
            throw new BadRequestException("Minimum budget cannot be more than maximum budget");
        }

        Page<RoommateGroup> result = groupRepository.search(
                blankToNull(city), blankToNull(locality), minBudget, maxBudget,
                PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));

        Map<Long, Integer> counts = new HashMap<>();
        if (!result.isEmpty()) {
            List<Long> ids = result.getContent().stream().map(RoommateGroup::getId).toList();
            for (Object[] row : memberRepository.countActiveByGroupIds(ids)) {
                counts.put((Long) row[0], ((Number) row[1]).intValue());
            }
        }

        List<GroupSummary> items = result.getContent().stream()
                .map(g -> GroupSummary.from(g, counts.getOrDefault(g.getId(), 0)))
                .toList();
        return PageResponse.of(items, page, size, result.getTotalElements());
    }

    @Transactional
    public InvitationResponse invite(Long userId, Long groupId, Long receiverId) {
        User me = activeUserService.loadActiveUser(userId);
        activeUserService.requireVerified(me);
        RoommateGroup group = findGroup(groupId);
        requireCreator(group, userId);

        if (group.getGroupStatus() == GroupStatus.CLOSED) {
            throw new ConflictException("This group is closed");
        }
        if (userId.equals(receiverId)) {
            throw new BadRequestException("You cannot invite yourself");
        }

        boolean blocked = blockRepository.existsByBlockerIdAndBlockedId(userId, receiverId)
                || blockRepository.existsByBlockerIdAndBlockedId(receiverId, userId);
        User receiver = userRepository.findById(receiverId)
                .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                .orElse(null);
        if (blocked || receiver == null) {
            throw new NotFoundException(USER_NOT_FOUND);
        }

        long activeMembers = memberRepository.countByGroupIdAndMembershipStatus(groupId, MembershipStatus.ACTIVE);
        if (activeMembers >= group.getRequiredMembers()) {
            throw new ConflictException("This group is already full");
        }
        if (memberRepository.existsByGroupIdAndUserIdAndMembershipStatus(groupId, receiverId, MembershipStatus.ACTIVE)) {
            throw new ConflictException("This person is already a member");
        }
        if (connectionRepository.countAcceptedBetween(userId, receiverId) == 0) {
            throw new ForbiddenException("You can only invite people you are connected with");
        }
        if (invitationRepository.existsByGroupIdAndReceiverIdAndStatus(groupId, receiverId, InvitationStatus.PENDING)) {
            throw new ConflictException("This person already has a pending invitation");
        }

        GroupInvitation invitation = new GroupInvitation();
        invitation.setGroup(group);
        invitation.setSender(me);
        invitation.setReceiver(receiver);
        invitationRepository.saveAndFlush(invitation);

        notificationService.create(receiverId, NotificationType.GROUP_INVITATION, "Group invitation",
                me.getFullName() + " invited you to join " + group.getGroupName(), invitation.getId());

        return InvitationResponse.from(invitation);
    }

    @Transactional
    public InvitationResponse respond(Long userId, Long invitationId, boolean accept) {
        User me = activeUserService.loadActiveUser(userId);

        GroupInvitation invitation = invitationRepository.findById(invitationId)
                .filter(i -> i.getReceiver().getId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Invitation not found"));

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new ConflictException("This invitation was already "
                    + invitation.getStatus().name().toLowerCase(Locale.ROOT));
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        if (!accept) {
            invitation.setStatus(InvitationStatus.REJECTED);
            invitation.setRespondedAt(now);
            invitationRepository.saveAndFlush(invitation);
            return InvitationResponse.from(invitation);
        }

        RoommateGroup group = groupRepository.findByIdForUpdate(invitation.getGroup().getId())
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));

        if (group.getGroupStatus() == GroupStatus.CLOSED) {
            throw new ConflictException("This group is closed");
        }
        long activeMembers = memberRepository.countByGroupIdAndMembershipStatus(group.getId(), MembershipStatus.ACTIVE);
        if (activeMembers >= group.getRequiredMembers()) {
            throw new ConflictException("This group is already full");
        }

        GroupMember membership = memberRepository.findByGroupIdAndUserId(group.getId(), userId).orElseGet(() -> {
            GroupMember created = new GroupMember();
            created.setGroup(group);
            created.setUser(me);
            return created;
        });
        if (membership.getId() != null && membership.getMembershipStatus() == MembershipStatus.ACTIVE) {
            throw new ConflictException("You are already a member of this group");
        }
        membership.setMembershipStatus(MembershipStatus.ACTIVE);
        membership.setJoinedAt(now);
        memberRepository.saveAndFlush(membership);

        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitation.setRespondedAt(now);
        invitationRepository.saveAndFlush(invitation);

        for (GroupMember member : memberRepository.findActiveMembers(group.getId())) {
            if (!member.getUser().getId().equals(userId)) {
                notificationService.create(member.getUser().getId(), NotificationType.GROUP_INVITATION_ACCEPTED,
                        "New group member", me.getFullName() + " joined " + group.getGroupName(), group.getId());
            }
        }
        return InvitationResponse.from(invitation);
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> receivedInvitations(Long userId, InvitationStatus status) {
        activeUserService.loadActiveUser(userId);
        return invitationRepository.findReceived(userId, status, LIST_LIMIT).stream()
                .map(InvitationResponse::from).toList();
    }

    @Transactional
    public void leave(Long userId, Long groupId) {
        activeUserService.loadActiveUser(userId);
        RoommateGroup group = findGroup(groupId);

        GroupMember membership = memberRepository.findByGroupIdAndUserId(groupId, userId)
                .filter(m -> m.getMembershipStatus() == MembershipStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));

        if (group.getCreator().getId().equals(userId)) {
            throw new ConflictException("The creator cannot leave. Close the group instead");
        }

        membership.setMembershipStatus(MembershipStatus.LEFT);
        memberRepository.saveAndFlush(membership);
    }

    @Transactional
    public GroupResponse close(Long userId, Long groupId) {
        activeUserService.loadActiveUser(userId);
        findGroup(groupId);
        RoommateGroup group = groupRepository.findByIdForUpdate(groupId)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));
        requireCreator(group, userId);

        if (group.getGroupStatus() == GroupStatus.CLOSED) {
            throw new ConflictException("This group is already closed");
        }
        group.setGroupStatus(GroupStatus.CLOSED);
        groupRepository.saveAndFlush(group);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (GroupInvitation pending : invitationRepository.findByGroupIdAndStatus(groupId, InvitationStatus.PENDING)) {
            pending.setStatus(InvitationStatus.CANCELLED);
            pending.setRespondedAt(now);
        }
        invitationRepository.flush();

        return GroupResponse.of(group, memberRepository.findActiveMembers(groupId), userId);
    }

    private RoommateGroup findGroup(Long groupId) {
        return groupRepository.findById(groupId).orElseThrow(() -> new NotFoundException(NOT_FOUND));
    }

    private boolean canView(RoommateGroup group, Long viewerId) {
        if (memberRepository.existsByGroupIdAndUserIdAndMembershipStatus(
                group.getId(), viewerId, MembershipStatus.ACTIVE)) {
            return true;
        }
        if (invitationRepository.existsByGroupIdAndReceiverIdAndStatus(
                group.getId(), viewerId, InvitationStatus.PENDING)) {
            return true;
        }
        return group.getGroupStatus() == GroupStatus.OPEN
                && group.getCreator().getAccountStatus() == AccountStatus.ACTIVE;
    }

    private void requireCreator(RoommateGroup group, Long userId) {
        if (group.getCreator().getId().equals(userId)) {
            return;
        }
        boolean member = memberRepository.existsByGroupIdAndUserIdAndMembershipStatus(
                group.getId(), userId, MembershipStatus.ACTIVE);
        if (member) {
            throw new ForbiddenException("Only the group creator can do this");
        }
        throw new NotFoundException(NOT_FOUND);
    }

    private void validate(GroupRequest request) {
        boolean hasMin = request.budgetMin() != null;
        boolean hasMax = request.budgetMax() != null;
        if (hasMin != hasMax) {
            throw new BadRequestException("Provide both minimum and maximum budget, or neither");
        }
        if (hasMin && request.budgetMin().compareTo(request.budgetMax()) > 0) {
            throw new BadRequestException("Minimum budget cannot be more than maximum budget");
        }
    }

    private void apply(RoommateGroup group, GroupRequest request) {
        group.setGroupName(request.groupName().trim());
        group.setCity(request.city().trim());
        group.setLocality(blankToNull(request.locality()));
        group.setBudgetMin(request.budgetMin());
        group.setBudgetMax(request.budgetMax());
        group.setRequiredMembers(request.requiredMembers());
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}