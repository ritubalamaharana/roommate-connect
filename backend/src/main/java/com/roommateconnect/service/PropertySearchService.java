package com.roommateconnect.service;

import com.roommateconnect.dto.PageResponse;
import com.roommateconnect.dto.PropertySort;
import com.roommateconnect.dto.PropertySummary;
import com.roommateconnect.entity.Amenity;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.PropertyType;
import com.roommateconnect.entity.Room;
import com.roommateconnect.entity.RoomStatus;
import com.roommateconnect.entity.UserProfile;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.repository.PropertyRepository;
import com.roommateconnect.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PropertySearchService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_PAGE_NUMBER = 10_000;
    private static final int RELEVANCE_POOL = 300;

    private final ActiveUserService activeUserService;
    private final PropertyRepository propertyRepository;
    private final UserProfileRepository profileRepository;

    public record Filters(String city, String locality, BigDecimal minRent, BigDecimal maxRent,
                          PropertyType propertyType, LocalDate availableBy, List<Amenity> amenities,
                          PropertySort sort, int page, int size) {
    }

    private record Scored(Property property, int points, List<String> reasons) {
    }

    @Transactional(readOnly = true)
    public PageResponse<PropertySummary> search(Long userId, Filters f) {
        if (userId != null) activeUserService.loadActiveUser(userId);
        validate(f);

        UserProfile profile = userId == null ? null : profileRepository.findByUserId(userId).orElse(null);

        List<Amenity> amenities = f.amenities() == null ? List.of() : f.amenities().stream().distinct().toList();
        long amenityCount = amenities.size();
        List<Amenity> amenityParam = amenities.isEmpty() ? List.of(Amenity.WIFI) : amenities;

        boolean byRelevance = f.sort() == PropertySort.RELEVANCE && profile != null;
        Pageable pageable = byRelevance
                ? PageRequest.of(0, RELEVANCE_POOL, newestFirst())
                : PageRequest.of(f.page(), f.size(), sortFor(f.sort()));

        Page<Property> result = propertyRepository.search(
                userId, blankToNull(f.city()), blankToNull(f.locality()), f.propertyType(), f.availableBy(),
                f.minRent(), f.maxRent(), amenityParam, amenityCount, pageable);

        List<Scored> scored = result.getContent().stream().map(p -> score(p, profile)).toList();

        if (!byRelevance) {
            List<PropertySummary> items = scored.stream().map(this::toSummary).toList();
            return PageResponse.of(items, f.page(), f.size(), result.getTotalElements());
        }

        List<Scored> ranked = new ArrayList<>(scored);
        ranked.sort(Comparator.comparingInt(Scored::points).reversed());

        int from = (int) Math.min((long) f.page() * f.size(), ranked.size());
        int to = Math.min(from + f.size(), ranked.size());
        List<PropertySummary> items = ranked.subList(from, to).stream().map(this::toSummary).toList();
        return PageResponse.of(items, f.page(), f.size(), ranked.size());
    }

    private void validate(Filters f) {
        if (f.page() < 0 || f.page() > MAX_PAGE_NUMBER) {
            throw new BadRequestException("Page must be between 0 and " + MAX_PAGE_NUMBER);
        }
        if (f.size() < 1 || f.size() > MAX_PAGE_SIZE) {
            throw new BadRequestException("Size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (f.minRent() != null && f.minRent().signum() < 0) {
            throw new BadRequestException("Minimum rent cannot be negative");
        }
        if (f.maxRent() != null && f.maxRent().signum() < 0) {
            throw new BadRequestException("Maximum rent cannot be negative");
        }
        if (f.minRent() != null && f.maxRent() != null && f.minRent().compareTo(f.maxRent()) > 0) {
            throw new BadRequestException("Minimum rent cannot be more than maximum rent");
        }
    }

    private Sort newestFirst() {
        return Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
    }

    private Sort sortFor(PropertySort sort) {
        return switch (sort) {
            case RENT_ASC -> Sort.by(Sort.Order.asc("monthlyRent"), Sort.Order.desc("id"));
            case RENT_DESC -> Sort.by(Sort.Order.desc("monthlyRent"), Sort.Order.desc("id"));
            case NEWEST, RELEVANCE -> newestFirst();
        };
    }

    private PropertySummary toSummary(Scored s) {
        return PropertySummary.from(s.property(), s.points(), s.reasons());
    }

    private Scored score(Property p, UserProfile profile) {
        if (profile == null) {
            return new Scored(p, 0, List.of());
        }

        int points = 0;
        List<String> reasons = new ArrayList<>();

        if (sameText(p.getCity(), profile.getPreferredCity())) {
            points += 25;
            reasons.add("Same city as your preference");
        }
        if (sameText(p.getLocality(), profile.getPreferredLocality())) {
            points += 25;
            reasons.add("Same locality as your preference");
        }
        if (fitsBudget(p, profile)) {
            points += 30;
            reasons.add("Rent fits your budget");
        }
        if (profile.getMoveInDate() != null
                && (p.getAvailableFrom() == null || !p.getAvailableFrom().isAfter(profile.getMoveInDate()))) {
            points += 20;
            reasons.add("Available by your move-in date");
        }
        return new Scored(p, points, reasons);
    }

    private boolean fitsBudget(Property p, UserProfile profile) {
        BigDecimal min = profile.getMonthlyBudgetMin();
        BigDecimal max = profile.getMonthlyBudgetMax();
        if (min == null || max == null) {
            return false;
        }
        if (inRange(p.getMonthlyRent(), min, max)) {
            return true;
        }
        return p.getRooms().stream()
                .filter(r -> r.getStatus() == RoomStatus.AVAILABLE)
                .map(Room::getMonthlyRentPerBed)
                .anyMatch(rent -> inRange(rent, min, max));
    }

    private boolean inRange(BigDecimal value, BigDecimal min, BigDecimal max) {
        return value != null && value.compareTo(min) >= 0 && value.compareTo(max) <= 0;
    }

    private boolean sameText(String a, String b) {
        return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}