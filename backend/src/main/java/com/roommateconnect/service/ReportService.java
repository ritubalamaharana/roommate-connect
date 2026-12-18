package com.roommateconnect.service;

import com.roommateconnect.dto.ReportRequest;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.Report;
import com.roommateconnect.entity.ReportStatus;
import com.roommateconnect.entity.User;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.ConflictException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.PropertyRepository;
import com.roommateconnect.repository.ReportRepository;
import com.roommateconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ActiveUserService activeUserService;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final PropertyService propertyService;
    private final ReportRepository reportRepository;

    @Transactional
    public void create(Long userId, ReportRequest request) {
        User me = activeUserService.loadActiveUser(userId);

        boolean hasUser = request.reportedUserId() != null;
        boolean hasProperty = request.propertyId() != null;
        if (hasUser == hasProperty) {
            throw new BadRequestException("Provide either reportedUserId or propertyId");
        }

        Report report = new Report();
        report.setReporter(me);
        report.setReason(request.reason());
        report.setDescription(clean(request.description()));

        if (hasUser) {
            if (userId.equals(request.reportedUserId())) {
                throw new BadRequestException("You cannot report yourself");
            }
            User target = userRepository.findById(request.reportedUserId())
                    .orElseThrow(() -> new NotFoundException("User not found"));
            if (reportRepository.existsByReporterIdAndReportedUserIdAndStatus(
                    userId, target.getId(), ReportStatus.OPEN)) {
                throw new ConflictException("You already reported this user. The report is being reviewed");
            }
            report.setReportedUser(target);
        } else {
            Property property = propertyRepository.findByIdAndDeletedAtIsNull(request.propertyId())
                    .filter(p -> p.getOwner().getId().equals(userId) || propertyService.visibleToOthers(p))
                    .orElseThrow(() -> new NotFoundException("Property not found"));
            if (property.getOwner().getId().equals(userId)) {
                throw new BadRequestException("You cannot report your own listing");
            }
            if (reportRepository.existsByReporterIdAndPropertyIdAndStatus(
                    userId, property.getId(), ReportStatus.OPEN)) {
                throw new ConflictException("You already reported this listing. The report is being reviewed");
            }
            report.setProperty(property);
        }

        reportRepository.save(report);
    }

    private String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}