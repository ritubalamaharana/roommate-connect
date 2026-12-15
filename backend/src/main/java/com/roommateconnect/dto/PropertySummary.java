package com.roommateconnect.dto;

import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.PropertyType;
import com.roommateconnect.entity.Room;
import com.roommateconnect.entity.RoomStatus;
import com.roommateconnect.entity.VerificationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public record PropertySummary(
        Long id,
        String title,
        String city,
        String locality,
        BigDecimal monthlyRent,
        BigDecimal lowestRentPerBed,
        int availableBeds,
        PropertyType propertyType,
        LocalDate availableFrom,
        List<String> amenities,
        String coverImageUrl,
        VerificationStatus verificationStatus,
        String verificationNote,
        int relevanceScore,
        List<String> relevanceReasons) {

    public static PropertySummary from(Property p, int score, List<String> reasons) {
        List<Room> openRooms = p.getRooms().stream()
                .filter(r -> r.getStatus() == RoomStatus.AVAILABLE)
                .toList();

        BigDecimal lowest = openRooms.stream()
                .map(Room::getMonthlyRentPerBed)
                .min(Comparator.naturalOrder())
                .orElse(null);

        int beds = openRooms.stream().mapToInt(Room::getAvailableBeds).sum();

        String cover = p.getImages().isEmpty() ? null : p.getImages().get(0).getImageUrl();

        String note = switch (p.getVerificationStatus()) {
            case UNVERIFIED -> "Not checked by RoomMate Connect yet";
            case VERIFIED -> "Reviewed by an administrator (not a guarantee)";
            case REJECTED -> "Rejected by an administrator";
        };

        return new PropertySummary(
                p.getId(), p.getTitle(), p.getCity(), p.getLocality(),
                p.getMonthlyRent(), lowest, beds, p.getPropertyType(), p.getAvailableFrom(),
                p.getAmenities().stream().map(Enum::name).sorted().toList(),
                cover, p.getVerificationStatus(), note, score, reasons);
    }
}