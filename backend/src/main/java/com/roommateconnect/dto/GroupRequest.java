package com.roommateconnect.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record GroupRequest(

        @NotBlank(message = "Group name is required")
        @Size(min = 3, max = 120, message = "Group name must be 3 to 120 characters")
        String groupName,

        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City must be at most 100 characters")
        String city,

        @Size(max = 150, message = "Locality must be at most 150 characters")
        String locality,

        @DecimalMin(value = "0.00", message = "Minimum budget cannot be negative")
        @Digits(integer = 8, fraction = 2, message = "Minimum budget: at most 8 digits and 2 decimals")
        BigDecimal budgetMin,

        @DecimalMin(value = "0.00", message = "Maximum budget cannot be negative")
        @Digits(integer = 8, fraction = 2, message = "Maximum budget: at most 8 digits and 2 decimals")
        BigDecimal budgetMax,

        @NotNull(message = "Required members is required")
        @Min(value = 2, message = "A group needs at least 2 members")
        @Max(value = 10, message = "A group can have at most 10 members")
        Integer requiredMembers
) {
}