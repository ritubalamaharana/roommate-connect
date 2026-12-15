package com.roommateconnect.dto;

import com.roommateconnect.entity.AvailabilityStatus;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.PropertyType;
import com.roommateconnect.entity.RoomStatus;
import com.roommateconnect.entity.RoomType;
import com.roommateconnect.entity.VerificationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PropertyResponse(
        Long id,
        String title,
        String description,
        String city,
        String locality,
        String approximateAddress,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal monthlyRent,
        BigDecimal deposit,
        PropertyType propertyType,
        AvailabilityStatus availabilityStatus,
        VerificationStatus verificationStatus,
        String verificationNote,
        LocalDate availableFrom,
        List<String> amenities,
        List<RoomInfo> rooms,
        List<ImageInfo> images,
        OwnerInfo owner,
        boolean ownedByMe,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public record RoomInfo(Long id, RoomType roomType, int totalBeds, int availableBeds,
                           BigDecimal monthlyRentPerBed, RoomStatus status) {
    }

    public record ImageInfo(Long id, String imageUrl, int displayOrder) {
    }

    public record OwnerInfo(Long id, String fullName) {
    }

    public static PropertyResponse from(Property p, boolean ownedByMe) {
        List<String> amenities = p.getAmenities().stream().map(Enum::name).sorted().toList();

        List<RoomInfo> rooms = p.getRooms().stream()
                .map(r -> new RoomInfo(r.getId(), r.getRoomType(), r.getTotalBeds(),
                        r.getAvailableBeds(), r.getMonthlyRentPerBed(), r.getStatus()))
                .toList();

        List<ImageInfo> images = p.getImages().stream()
                .map(i -> new ImageInfo(i.getId(), i.getImageUrl(), i.getDisplayOrder()))
                .toList();

        return new PropertyResponse(
                p.getId(),
                p.getTitle(),
                p.getDescription(),
                p.getCity(),
                p.getLocality(),
                p.getApproximateAddress(),
                p.getLatitude(),
                p.getLongitude(),
                p.getMonthlyRent(),
                p.getDeposit(),
                p.getPropertyType(),
                p.getAvailabilityStatus(),
                p.getVerificationStatus(),
                noteFor(p.getVerificationStatus()),
                p.getAvailableFrom(),
                amenities,
                rooms,
                images,
                new OwnerInfo(p.getOwner().getId(), p.getOwner().getFullName()),
                ownedByMe,
                p.getCreatedAt(),
                p.getUpdatedAt());
    }

    private static String noteFor(VerificationStatus status) {
        return switch (status) {
            case UNVERIFIED -> "This listing has not been checked by RoomMate Connect. "
                    + "Verify the details yourself before paying any money.";
            case VERIFIED -> "An administrator has reviewed this listing. "
                    + "This is not a guarantee of safety, so still verify details yourself.";
            case REJECTED -> "An administrator rejected this listing.";
        };
    }
}