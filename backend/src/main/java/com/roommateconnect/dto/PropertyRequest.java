package com.roommateconnect.dto;

import com.roommateconnect.entity.Amenity;
import com.roommateconnect.entity.PropertyType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record PropertyRequest(

        @NotBlank(message = "Title is required")
        @Size(min = 3, max = 200, message = "Title must be 3 to 200 characters")
        String title,

        @Size(max = 5000, message = "Description must be at most 5000 characters")
        String description,

        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City must be at most 100 characters")
        String city,

        @NotBlank(message = "Locality is required")
        @Size(max = 150, message = "Locality must be at most 150 characters")
        String locality,

        @Size(max = 255, message = "Address must be at most 255 characters")
        String approximateAddress,

        @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90")
        @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90")
        @Digits(integer = 3, fraction = 7, message = "Latitude: at most 7 decimals")
        BigDecimal latitude,

        @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180")
        @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180")
        @Digits(integer = 3, fraction = 7, message = "Longitude: at most 7 decimals")
        BigDecimal longitude,

        @NotNull(message = "Monthly rent is required")
        @DecimalMin(value = "0.01", message = "Monthly rent must be more than 0")
        @Digits(integer = 8, fraction = 2, message = "Monthly rent: at most 8 digits and 2 decimals")
        BigDecimal monthlyRent,

        @DecimalMin(value = "0.00", message = "Deposit cannot be negative")
        @Digits(integer = 8, fraction = 2, message = "Deposit: at most 8 digits and 2 decimals")
        BigDecimal deposit,

        @NotNull(message = "Property type is required")
        PropertyType propertyType,

        LocalDate availableFrom,

        Set<Amenity> amenities,

        @Size(max = 20, message = "At most 20 rooms")
        List<@NotNull(message = "A room entry cannot be null") @Valid RoomRequest> rooms
) {
}