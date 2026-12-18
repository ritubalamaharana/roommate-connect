package com.roommateconnect.dto;

import com.roommateconnect.entity.AvailabilityStatus;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.PropertyType;
import com.roommateconnect.entity.VerificationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminListingResponse(
        Long id,
        String title,
        String city,
        String locality,
        BigDecimal monthlyRent,
        PropertyType propertyType,
        AvailabilityStatus availabilityStatus,
        VerificationStatus verificationStatus,
        int photoCount,
        OwnerInfo owner,
        LocalDateTime createdAt) {

    public record OwnerInfo(Long id, String fullName, String email) {
    }

    public static AdminListingResponse from(Property p) {
        return new AdminListingResponse(p.getId(), p.getTitle(), p.getCity(), p.getLocality(),
                p.getMonthlyRent(), p.getPropertyType(), p.getAvailabilityStatus(), p.getVerificationStatus(),
                p.getImages().size(),
                new OwnerInfo(p.getOwner().getId(), p.getOwner().getFullName(), p.getOwner().getEmail()),
                p.getCreatedAt());
    }
}