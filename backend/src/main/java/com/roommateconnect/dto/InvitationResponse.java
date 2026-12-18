package com.roommateconnect.dto;

import com.roommateconnect.dto.ConnectionResponse.UserBrief;
import com.roommateconnect.entity.GroupInvitation;
import com.roommateconnect.entity.InvitationStatus;

import java.time.LocalDateTime;

public record InvitationResponse(
        Long id,
        InvitationStatus status,
        Long groupId,
        String groupName,
        UserBrief sender,
        UserBrief receiver,
        LocalDateTime createdAt,
        LocalDateTime respondedAt) {

    public static InvitationResponse from(GroupInvitation i) {
        return new InvitationResponse(i.getId(), i.getStatus(), i.getGroup().getId(), i.getGroup().getGroupName(),
                UserBrief.of(i.getSender()), UserBrief.of(i.getReceiver()), i.getCreatedAt(), i.getRespondedAt());
    }
}