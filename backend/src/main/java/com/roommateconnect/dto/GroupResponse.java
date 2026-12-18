package com.roommateconnect.dto;

import com.roommateconnect.dto.ConnectionResponse.UserBrief;
import com.roommateconnect.entity.GroupMember;
import com.roommateconnect.entity.GroupStatus;
import com.roommateconnect.entity.RoommateGroup;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record GroupResponse(
        Long id,
        String groupName,
        String city,
        String locality,
        BigDecimal budgetMin,
        BigDecimal budgetMax,
        int requiredMembers,
        int memberCount,
        int spotsLeft,
        GroupStatus status,
        UserBrief creator,
        List<UserBrief> members,
        boolean member,
        boolean createdByMe,
        LocalDateTime createdAt) {

    public static GroupResponse of(RoommateGroup g, List<GroupMember> activeMembers, Long viewerId) {
        List<UserBrief> members = activeMembers.stream().map(m -> UserBrief.of(m.getUser())).toList();
        boolean isMember = activeMembers.stream().anyMatch(m -> m.getUser().getId().equals(viewerId));

        return new GroupResponse(
                g.getId(), g.getGroupName(), g.getCity(), g.getLocality(),
                g.getBudgetMin(), g.getBudgetMax(), g.getRequiredMembers(),
                members.size(), Math.max(0, g.getRequiredMembers() - members.size()),
                g.getGroupStatus(), UserBrief.of(g.getCreator()), members,
                isMember, g.getCreator().getId().equals(viewerId), g.getCreatedAt());
    }
}