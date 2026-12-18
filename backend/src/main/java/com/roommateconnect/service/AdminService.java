package com.roommateconnect.service;

import com.roommateconnect.dto.AdminListingResponse;
import com.roommateconnect.dto.AdminReportResponse;
import com.roommateconnect.dto.AdminStatsResponse;
import com.roommateconnect.dto.AdminUserResponse;
import com.roommateconnect.dto.PageResponse;
import com.roommateconnect.entity.AccountStatus;
import com.roommateconnect.entity.NotificationType;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.Report;
import com.roommateconnect.entity.ReportStatus;
import com.roommateconnect.entity.Role;
import com.roommateconnect.entity.User;
import com.roommateconnect.entity.VerificationStatus;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.ConflictException;
import com.roommateconnect.exception.ForbiddenException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.AdminPropertyRepository;
import com.roommateconnect.repository.AdminUserRepository;
import com.roommateconnect.repository.ConnectionRequestRepository;
import com.roommateconnect.repository.MessageRepository;
import com.roommateconnect.repository.PropertyRepository;
import com.roommateconnect.repository.RefreshTokenRepository;
import com.roommateconnect.repository.ReportRepository;
import com.roommateconnect.repository.RoommateGroupRepository;
import com.roommateconnect.repository.VisitRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AdminService {

    private static final int MAX_PAGE_SIZE = 50;

    private final ActiveUserService activeUserService;
    private final AdminUserRepository adminUserRepository;
    private final AdminPropertyRepository adminPropertyRepository;
    private final PropertyRepository propertyRepository;
    private final ReportRepository reportRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final NotificationService notificationService;
    private final RoommateGroupRepository groupRepository;
    private final ConnectionRequestRepository connectionRepository;
    private final VisitRequestRepository visitRepository;
    private final MessageRepository messageRepository;

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> listUsers(Long adminId, AccountStatus status, Role role,
                                                     String q, int page, int size) {
        requireAdmin(adminId);

        String pattern = (q == null || q.isBlank()) ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        Page<User> result = adminUserRepository.adminSearch(status, pattern, role, pageRequest(page, size));

        return PageResponse.of(result.getContent().stream().map(AdminUserResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional
    public AdminUserResponse suspend(Long adminId, Long targetId) {
        requireAdmin(adminId);
        if (adminId.equals(targetId)) {
            throw new BadRequestException("You cannot suspend yourself");
        }

        User target = adminUserRepository.findById(targetId)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (target.getRoles().stream().anyMatch(r -> r.getRole() == Role.ADMIN)) {
            throw new ConflictException("Administrator accounts cannot be suspended here");
        }
        if (target.getAccountStatus() == AccountStatus.SUSPENDED) {
            return AdminUserResponse.from(target);
        }

        target.setAccountStatus(AccountStatus.SUSPENDED);
        adminUserRepository.saveAndFlush(target);
        refreshTokenRepository.revokeAllForUser(targetId);

        return AdminUserResponse.from(target);
    }

    @Transactional
    public AdminUserResponse reactivate(Long adminId, Long targetId) {
        requireAdmin(adminId);

        User target = adminUserRepository.findById(targetId)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (target.getAccountStatus() == AccountStatus.ACTIVE) {
            return AdminUserResponse.from(target);
        }

        target.setAccountStatus(AccountStatus.ACTIVE);
        adminUserRepository.saveAndFlush(target);
        return AdminUserResponse.from(target);
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminListingResponse> listListings(Long adminId, VerificationStatus status,
                                                           int page, int size) {
        requireAdmin(adminId);

        Page<Property> result = adminPropertyRepository.adminSearch(status, pageRequest(page, size));
        return PageResponse.of(result.getContent().stream().map(AdminListingResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional
    public AdminListingResponse reviewListing(Long adminId, Long propertyId, boolean approve) {
        requireAdmin(adminId);

        Property property = propertyRepository.findByIdAndDeletedAtIsNull(propertyId)
                .orElseThrow(() -> new NotFoundException("Property not found"));

        VerificationStatus newStatus = approve ? VerificationStatus.VERIFIED : VerificationStatus.REJECTED;
        if (property.getVerificationStatus() == newStatus) {
            return AdminListingResponse.from(property);
        }

        property.setVerificationStatus(newStatus);
        propertyRepository.saveAndFlush(property);

        notificationService.create(property.getOwner().getId(), NotificationType.PROPERTY_AVAILABILITY,
                approve ? "Listing approved" : "Listing rejected",
                approve
                        ? "An administrator reviewed and approved your listing \"" + property.getTitle() + "\""
                        : "An administrator rejected your listing \"" + property.getTitle() + "\"",
                property.getId());

        return AdminListingResponse.from(property);
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminReportResponse> listReports(Long adminId, ReportStatus status, int page, int size) {
        requireAdmin(adminId);

        Page<Report> result = reportRepository.findByOptionalStatus(status, pageRequest(page, size));
        return PageResponse.of(result.getContent().stream().map(AdminReportResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional
    public AdminReportResponse handleReport(Long adminId, Long reportId, boolean resolve) {
        User admin = requireAdmin(adminId);

        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new NotFoundException("Report not found"));
        if (report.getStatus() != ReportStatus.OPEN) {
            throw new ConflictException("This report was already " + report.getStatus().name().toLowerCase(Locale.ROOT));
        }

        report.setStatus(resolve ? ReportStatus.RESOLVED : ReportStatus.DISMISSED);
        report.setHandledBy(admin);
        report.setHandledAt(LocalDateTime.now(ZoneOffset.UTC));
        reportRepository.saveAndFlush(report);

        return AdminReportResponse.from(report);
    }

    @Transactional(readOnly = true)
    public AdminStatsResponse stats(Long adminId) {
        requireAdmin(adminId);

        return new AdminStatsResponse(
                new AdminStatsResponse.Users(
                        adminUserRepository.count(),
                        adminUserRepository.countByAccountStatus(AccountStatus.ACTIVE),
                        adminUserRepository.countByAccountStatus(AccountStatus.SUSPENDED)),
                new AdminStatsResponse.Listings(
                        adminPropertyRepository.countByDeletedAtIsNull(),
                        adminPropertyRepository.countByDeletedAtIsNullAndVerificationStatus(VerificationStatus.UNVERIFIED),
                        adminPropertyRepository.countByDeletedAtIsNullAndVerificationStatus(VerificationStatus.VERIFIED),
                        adminPropertyRepository.countByDeletedAtIsNullAndVerificationStatus(VerificationStatus.REJECTED)),
                reportRepository.countByStatus(ReportStatus.OPEN),
                new AdminStatsResponse.Activity(
                        groupRepository.count(),
                        connectionRepository.count(),
                        visitRepository.count(),
                        messageRepository.count()));
    }

    private User requireAdmin(Long userId) {
        User user = activeUserService.loadActiveUser(userId);
        boolean admin = user.getRoles().stream().anyMatch(r -> r.getRole() == Role.ADMIN);
        if (!admin) {
            throw new ForbiddenException("Administrator access required");
        }
        return user;
    }

    private Pageable pageRequest(int page, int size) {
        if (page < 0 || page > 10_000) {
            throw new BadRequestException("Page must be between 0 and 10000");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Size must be between 1 and " + MAX_PAGE_SIZE);
        }
        return PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
    }
}