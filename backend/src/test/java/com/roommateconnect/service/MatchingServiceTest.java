package com.roommateconnect.service;

import com.roommateconnect.dto.MatchResult;
import com.roommateconnect.entity.AccommodationType;
import com.roommateconnect.entity.LifestyleOptions.Cleanliness;
import com.roommateconnect.entity.LifestyleOptions.Food;
import com.roommateconnect.entity.LifestyleOptions.Noise;
import com.roommateconnect.entity.LifestyleOptions.Sharing;
import com.roommateconnect.entity.LifestyleOptions.Smoking;
import com.roommateconnect.entity.LifestyleOptions.Social;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class MatchingServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 20);
    private static final Set<String> NO_NEARBY = Set.of();

    private final MatchingService service = new MatchingService();

    private static MatchProfile profile(String min, String max, String city, String locality,
                                        LocalDate date, AccommodationType type) {
        return new MatchProfile(new BigDecimal(min), new BigDecimal(max), city, locality, date, type,
                Cleanliness.MODERATE, Noise.QUIET, Social.BALANCED, Smoking.NO_SMOKING,
                Food.NO_PREFERENCE, Sharing.FLEXIBLE);
    }

    private static MatchProfile base() {
        return profile("5000", "9000", "Pune", "Baner", DATE, AccommodationType.SHARED_ROOM);
    }

    private static MatchProfile withoutLifestyle(MatchProfile p) {
        return new MatchProfile(p.budgetMin(), p.budgetMax(), p.city(), p.locality(), p.moveInDate(),
                p.accommodationType(), null, null, null, null, null, null);
    }

    private static double part(MatchResult result, String factor) {
        return result.components().stream()
                .filter(c -> c.factor().equals(factor))
                .findFirst().orElseThrow().score();
    }

    @Test
    void identicalProfilesScoreOneHundred() {
        MatchResult result = service.calculate(base(), base(), NO_NEARBY);

        assertThat(result.totalScore()).isCloseTo(100.0, within(0.05));
        assertThat(result.category()).isEqualTo(MatchResult.Category.EXCELLENT);
    }

    @Test
    void budgetsThatDoNotOverlapScoreZero() {
        MatchProfile other = profile("15000", "20000", "Pune", "Baner", DATE, AccommodationType.SHARED_ROOM);

        assertThat(part(service.calculate(base(), other, NO_NEARBY), "Budget")).isEqualTo(0.0);
    }

    @Test
    void partlyOverlappingBudgetsScoreInProportion() {
        MatchProfile other = profile("7000", "12000", "Pune", "Baner", DATE, AccommodationType.SHARED_ROOM);

        assertThat(part(service.calculate(base(), other, NO_NEARBY), "Budget")).isEqualTo(50.0);
    }

    @Test
    void differentCitiesScoreZeroForLocation() {
        MatchProfile other = profile("5000", "9000", "Bengaluru", "Koramangala", DATE, AccommodationType.SHARED_ROOM);

        assertThat(part(service.calculate(base(), other, NO_NEARBY), "Location")).isEqualTo(0.0);
    }

    @Test
    void nearbyLocalityScoresMoreThanADistantOne() {
        MatchProfile other = profile("5000", "9000", "Pune", "Wakad", DATE, AccommodationType.SHARED_ROOM);
        Set<String> nearby = Set.of(MatchingService.key("Baner", "Wakad"), MatchingService.key("Wakad", "Baner"));

        assertThat(part(service.calculate(base(), other, nearby), "Location")).isEqualTo(75.0);
        assertThat(part(service.calculate(base(), other, NO_NEARBY), "Location")).isEqualTo(40.0);
    }

    @Test
    void moveInTenDaysApartScoresSixtyFive() {
        MatchProfile other = profile("5000", "9000", "Pune", "Baner", DATE.plusDays(10), AccommodationType.SHARED_ROOM);

        assertThat(part(service.calculate(base(), other, NO_NEARBY), "Move-in date")).isEqualTo(65.0);
    }

    @Test
    void missingLifestyleAnswersGiveANeutralScoreNotZero() {
        MatchResult result = service.calculate(base(), withoutLifestyle(base()), NO_NEARBY);

        assertThat(part(result, "Lifestyle")).isEqualTo(50.0);
    }

    @Test
    void scoreIsTheSameInBothDirections() {
        MatchProfile a = base();
        MatchProfile b = profile("7000", "12000", "Pune", "Wakad", DATE.plusDays(8), AccommodationType.PRIVATE_ROOM);
        Set<String> nearby = Set.of(MatchingService.key("Baner", "Wakad"), MatchingService.key("Wakad", "Baner"));

        assertThat(service.calculate(a, b, nearby).totalScore())
                .isEqualTo(service.calculate(b, a, nearby).totalScore());
    }

    @Test
    void weightsThatDoNotAddUpToOneAreRejected() {
        assertThatThrownBy(() -> new MatchingService(0.5, 0.5, 0.5, 0.5, 0.5))
                .isInstanceOf(IllegalStateException.class);
    }
}