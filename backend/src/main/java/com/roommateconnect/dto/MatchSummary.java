package com.roommateconnect.dto;

import com.roommateconnect.entity.AccommodationType;
import com.roommateconnect.entity.Occupation;
import com.roommateconnect.entity.UserProfile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public record MatchSummary(
        Long userId,
        String fullName,
        Occupation occupation,
        String preferredCity,
        String preferredLocality,
        BigDecimal monthlyBudgetMin,
        BigDecimal monthlyBudgetMax,
        LocalDate moveInDate,
        AccommodationType accommodationType,
        double compatibilityScore,
        MatchResult.Category category,
        List<String> topReasons) {

    public static MatchSummary from(UserProfile p, MatchResult result) {
        List<String> reasons = result.components().stream()
                .sorted(Comparator.comparingDouble(MatchResult.Component::score).reversed())
                .limit(2)
                .map(c -> c.factor() + ": " + c.reason())
                .toList();

        return new MatchSummary(
                p.getUser().getId(),
                p.getUser().getFullName(),
                p.getOccupation(),
                p.getPreferredCity(),
                p.getPreferredLocality(),
                p.getMonthlyBudgetMin(),
                p.getMonthlyBudgetMax(),
                p.getMoveInDate(),
                p.getAccommodationType(),
                result.totalScore(),
                result.category(),
                reasons);
    }
}