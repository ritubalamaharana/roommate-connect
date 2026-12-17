package com.roommateconnect.service;

import com.roommateconnect.entity.AccommodationType;
import com.roommateconnect.entity.LifestyleOptions;
import com.roommateconnect.entity.RoommatePreference;
import com.roommateconnect.entity.UserProfile;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MatchProfile(
        BigDecimal budgetMin,
        BigDecimal budgetMax,
        String city,
        String locality,
        LocalDate moveInDate,
        AccommodationType accommodationType,
        LifestyleOptions.Cleanliness cleanliness,
        LifestyleOptions.Noise noise,
        LifestyleOptions.Social social,
        LifestyleOptions.Smoking smoking,
        LifestyleOptions.Food food,
        LifestyleOptions.Sharing sharing) {

    public static MatchProfile from(UserProfile profile, RoommatePreference preference) {
        return new MatchProfile(
                profile.getMonthlyBudgetMin(),
                profile.getMonthlyBudgetMax(),
                profile.getPreferredCity(),
                profile.getPreferredLocality(),
                profile.getMoveInDate(),
                profile.getAccommodationType(),
                preference == null ? null : preference.getCleanlinessPreference(),
                preference == null ? null : preference.getNoisePreference(),
                preference == null ? null : preference.getSocialPreference(),
                preference == null ? null : preference.getSmokingPreference(),
                preference == null ? null : preference.getFoodPreference(),
                preference == null ? null : preference.getSharingPreference());
    }
}