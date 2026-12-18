package com.roommateconnect.service;

import com.roommateconnect.dto.OwnerDashboardResponse;
import com.roommateconnect.dto.OwnerDashboardResponse.Listings;
import com.roommateconnect.dto.OwnerDashboardResponse.Visits;
import com.roommateconnect.dto.VisitResponse;
import com.roommateconnect.dto.VisitRole;
import com.roommateconnect.entity.AvailabilityStatus;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.Role;
import com.roommateconnect.entity.User;
import com.roommateconnect.entity.UserRole;
import com.roommateconnect.entity.VerificationStatus;
import com.roommateconnect.entity.VisitStatus;
import com.roommateconnect.exception.ForbiddenException;
import com.roommateconnect.repository.PropertyRepository;
import com.roommateconnect.repository.VisitStatsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OwnerDashboardService {

    private static final ZoneId PROPERTY_ZONE = ZoneId.of("Asia/Kolkata");

    private final ActiveUserService activeUserService;
    private final PropertyRepository propertyRepository;
    private final VisitStatsRepository visitStatsRepository;
    private final VisitService visitService;

    @Transactional(readOnly = true)
    public OwnerDashboardResponse dashboard(Long userId) {
        User user = activeUserService.loadActiveUser(userId);

        boolean allowed = user.getRoles().stream()
                .map(UserRole::getRole)
                .anyMatch(role -> role == Role.OWNER || role == Role.TENANT);
        if (!allowed) {
            throw new ForbiddenException("Only owners and tenants have a dashboard");
        }

        List<Property> mine = propertyRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId);
        Listings listings = new Listings(
                mine.size(),
                countAvailability(mine, AvailabilityStatus.AVAILABLE),
                countAvailability(mine, AvailabilityStatus.FILLED),
                countAvailability(mine, AvailabilityStatus.PAUSED),
                countVerification(mine, VerificationStatus.UNVERIFIED),
                countVerification(mine, VerificationStatus.VERIFIED),
                countVerification(mine, VerificationStatus.REJECTED));

        Visits visits = new Visits(
                visitStatsRepository.countByOwnerId(userId),
                visitStatsRepository.countByOwnerIdAndStatus(userId, VisitStatus.PENDING),
                visitStatsRepository.countByOwnerIdAndStatusAndProposedDateTimeAfter(
                        userId, VisitStatus.ACCEPTED, LocalDateTime.now(PROPERTY_ZONE)));

        List<VisitResponse> recent = visitService.myRequests(userId, VisitRole.OWNER, null).stream()
                .limit(5)
                .toList();

        return new OwnerDashboardResponse(listings, visits, recent);
    }

    private long countAvailability(List<Property> properties, AvailabilityStatus status) {
        return properties.stream().filter(p -> p.getAvailabilityStatus() == status).count();
    }

    private long countVerification(List<Property> properties, VerificationStatus status) {
        return properties.stream().filter(p -> p.getVerificationStatus() == status).count();
    }
}