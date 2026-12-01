package com.roommateconnect.dto;

import com.roommateconnect.entity.RoomType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record RoomRequest(

        @NotNull(message = "Room type is required")
        RoomType roomType,

        @NotNull(message = "Total beds is required")
        @Min(value = 1, message = "A room needs at least 1 bed")
        @Max(value = 50, message = "A room can have at most 50 beds")
        Integer totalBeds,

        @NotNull(message = "Available beds is required")
        @Min(value = 0, message = "Available beds cannot be negative")
        @Max(value = 50, message = "Available beds can be at most 50")
        Integer availableBeds,

        @NotNull(message = "Rent per bed is required")
        @DecimalMin(value = "0.01", message = "Rent per bed must be more than 0")
        @Digits(integer = 8, fraction = 2, message = "Rent per bed: at most 8 digits and 2 decimals")
        BigDecimal monthlyRentPerBed
) {
}