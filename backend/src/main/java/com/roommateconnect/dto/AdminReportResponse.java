package com.roommateconnect.dto;

import com.roommateconnect.dto.ConnectionResponse.UserBrief;
import com.roommateconnect.dto.VisitResponse.PropertyBrief;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.Report;
import com.roommateconnect.entity.ReportReason;
import com.roommateconnect.entity.ReportStatus;

import java.time.LocalDateTime;

public record AdminReportResponse(
        Long id,
        ReportStatus status,
        ReportReason reason,
        String description,
        UserBrief reporter,
        UserBrief reportedUser,
        PropertyBrief property,
        LocalDateTime createdAt,
        LocalDateTime handledAt) {

    public static AdminReportResponse from(Report r) {
        UserBrief reportedUser = r.getReportedUser() == null ? null : UserBrief.of(r.getReportedUser());

        PropertyBrief property = null;
        if (r.getProperty() != null) {
            Property p = r.getProperty();
            property = new PropertyBrief(p.getId(), p.getTitle(), p.getCity(), p.getLocality());
        }

        return new AdminReportResponse(r.getId(), r.getStatus(), r.getReason(), r.getDescription(),
                UserBrief.of(r.getReporter()), reportedUser, property, r.getCreatedAt(), r.getHandledAt());
    }
}