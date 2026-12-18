package com.roommateconnect.dto;

import com.roommateconnect.dto.ConnectionResponse.UserBrief;
import com.roommateconnect.entity.VisitRequest;
import com.roommateconnect.entity.VisitStatus;

import java.time.LocalDateTime;

public record VisitResponse(
        Long id,
        PropertyBrief property,
        UserBrief requester,
        UserBrief owner,
        LocalDateTime proposedDateTime,
        VisitStatus status,
        String note,
        boolean iAmOwner,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public record PropertyBrief(Long id, String title, String city, String locality) {
    }

    public static VisitResponse from(VisitRequest v, Long viewerId) {
        return new VisitResponse(
                v.getId(),
                new PropertyBrief(v.getProperty().getId(), v.getProperty().getTitle(),
                        v.getProperty().getCity(), v.getProperty().getLocality()),
                UserBrief.of(v.getRequester()),
                UserBrief.of(v.getOwner()),
                v.getProposedDateTime(), v.getStatus(), v.getNote(),
                v.getOwner().getId().equals(viewerId),
                v.getCreatedAt(), v.getUpdatedAt());
    }
}