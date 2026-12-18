package com.roommateconnect.dto;

import com.roommateconnect.dto.ConnectionResponse.UserBrief;
import com.roommateconnect.entity.RoommateGroup;

import java.math.BigDecimal;

public record GroupSummary(
        Long id,
        String groupName,
        String city,
        String locality,
        BigDecimal budgetMin,
        BigDecimal budgetMax,
        int requiredMembers,
        int memberCount,
        int spotsLeft,
        UserBrief creator) {

    public static GroupSummary from(RoommateGroup g, int memberCount) {
        return new GroupSummary(g.getId(), g.getGroupName(), g.getCity(), g.getLocality(),
                g.getBudgetMin(), g.getBudgetMax(), g.getRequiredMembers(),
                memberCount, Math.max(0, g.getRequiredMembers() - memberCount), UserBrief.of(g.getCreator()));
    }
}