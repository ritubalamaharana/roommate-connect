package com.roommateconnect.service;

import com.roommateconnect.dto.VisitCreateRequest;
import com.roommateconnect.dto.VisitResponse;
import com.roommateconnect.dto.VisitRole;
import com.roommateconnect.entity.NotificationType;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.User;
import com.roommateconnect.entity.VisitRequest;
import com.roommateconnect.entity.VisitStatus;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.ConflictException;
import com.roommateconnect.exception.ForbiddenException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.PropertyRepository;
import com.roommateconnect.repository.UserBlockRepository;
import com.roommateconnect.repository.VisitRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class VisitService {

    private static final String PROPERTY_NOT_FOUND = "Property not found";
    private static final String VISIT_NOT_FOUND = "Visit request not found";
    private static final ZoneId PROPERTY_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH);
    private static final Set<VisitStatus> OPEN_STATUSES =
            EnumSet.of(VisitStatus.PENDING, VisitStatus.RESCHEDULED, VisitStatus.ACCEPTED);
    private static final Pageable LIST_LIMIT = PageRequest.of(0, 100);

    private final ActiveUserService activeUserService;
    private final PropertyRepository propertyRepository;
    private final PropertyService propertyService;
    private final UserBlockRepository blockRepository;
    private final VisitRequestRepository visitRepository;
    private final NotificationService notificationService;

    @Transactional
    public VisitResponse create(Long userId, VisitCreateRequest request) {
        User me = activeUserService.loadActiveUser(userId);

        Property property = propertyRepository.findByIdAndDeletedAtIsNull(request.propertyId())
                .orElseThrow(() -> new NotFoundException(PROPERTY_NOT_FOUND));
        User owner = property.getOwner();

        if (owner.getId().equals(userId)) {
            throw new BadRequestException("You cannot request a visit to your own property");
        }
        boolean blocked = blockRepository.existsByBlockerIdAndBlockedId(userId, owner.getId())
                || blockRepository.existsByBlockerIdAndBlockedId(owner.getId(), userId);
        if (blocked || !propertyService.visibleToOthers(property)) {
            throw new NotFoundException(PROPERTY_NOT_FOUND);
        }

        validateTime(request.proposedDateTime());

        if (visitRepository.existsByPropertyIdAndRequesterIdAndStatusIn(property.getId(), userId, OPEN_STATUSES)) {
            throw new ConflictException("You already have an active visit request for this property");
        }

        VisitRequest visit = new VisitRequest();
        visit.setProperty(property);
        visit.setRequester(me);
        visit.setOwner(owner);
        visit.setProposedDateTime(request.proposedDateTime());
        visit.setNote(blankToNull(request.note()));
        visitRepository.saveAndFlush(visit);

        notificationService.create(owner.getId(), NotificationType.VISIT_REQUEST, "New visit request",
                me.getFullName() + " wants to visit \"" + property.getTitle() + "\" on "
                        + request.proposedDateTime().format(WHEN), visit.getId());

        return VisitResponse.from(visit, userId);
    }

    @Transactional(readOnly = true)
    public List<VisitResponse> myRequests(Long userId, VisitRole role, VisitStatus status) {
        activeUserService.loadActiveUser(userId);
        boolean asRequester = role != VisitRole.OWNER;
        boolean asOwner = role != VisitRole.REQUESTER;

        return visitRepository.findMine(userId, asRequester, asOwner, status, LIST_LIMIT).stream()
                .map(v -> VisitResponse.from(v, userId)).toList();
    }

    @Transactional
    public VisitResponse accept(Long userId, Long visitId) {
        User me = activeUserService.loadActiveUser(userId);
        VisitRequest visit = loadParticipantVisit(userId, visitId);
        boolean iAmOwner = visit.getOwner().getId().equals(userId);

        switch (visit.getStatus()) {
            case PENDING -> {
                if (!iAmOwner) {
                    throw new ForbiddenException("Only the property owner can accept a new request");
                }
            }
            case RESCHEDULED -> {
                if (iAmOwner) {
                    throw new ForbiddenException("The requester must accept a rescheduled time");
                }
            }
            default -> throw new ConflictException("This visit is already " + lower(visit.getStatus()));
        }

        visit.setStatus(VisitStatus.ACCEPTED);
        visitRepository.saveAndFlush(visit);
        notifyOther(visit, userId, "Visit confirmed",
                me.getFullName() + " confirmed the visit on " + visit.getProposedDateTime().format(WHEN));
        return VisitResponse.from(visit, userId);
    }

    @Transactional
    public VisitResponse reject(Long userId, Long visitId) {
        User me = activeUserService.loadActiveUser(userId);
        VisitRequest visit = loadParticipantVisit(userId, visitId);

        if (!visit.getOwner().getId().equals(userId)) {
            throw new ForbiddenException("Only the property owner can reject a request");
        }
        if (visit.getStatus() != VisitStatus.PENDING) {
            throw new ConflictException("This visit is already " + lower(visit.getStatus()));
        }

        visit.setStatus(VisitStatus.REJECTED);
        visitRepository.saveAndFlush(visit);
        notifyOther(visit, userId, "Visit request declined",
                me.getFullName() + " declined your visit request for \"" + visit.getProperty().getTitle() + "\"");
        return VisitResponse.from(visit, userId);
    }

    @Transactional
    public VisitResponse reschedule(Long userId, Long visitId, LocalDateTime newTime) {
        User me = activeUserService.loadActiveUser(userId);
        VisitRequest visit = loadParticipantVisit(userId, visitId);

        if (!visit.getOwner().getId().equals(userId)) {
            throw new ForbiddenException("Only the property owner can suggest another time");
        }
        if (visit.getStatus() != VisitStatus.PENDING) {
            throw new ConflictException("Only a new request can be rescheduled. This visit is "
                    + lower(visit.getStatus()));
        }
        validateTime(newTime);

        visit.setProposedDateTime(newTime);
        visit.setStatus(VisitStatus.RESCHEDULED);
        visitRepository.saveAndFlush(visit);
        notifyOther(visit, userId, "New visit time suggested",
                me.getFullName() + " suggested " + newTime.format(WHEN) + " instead. Please confirm or cancel");
        return VisitResponse.from(visit, userId);
    }

    @Transactional
    public VisitResponse cancel(Long userId, Long visitId) {
        User me = activeUserService.loadActiveUser(userId);
        VisitRequest visit = loadParticipantVisit(userId, visitId);

        if (!OPEN_STATUSES.contains(visit.getStatus())) {
            throw new ConflictException("This visit is already " + lower(visit.getStatus()));
        }

        visit.setStatus(VisitStatus.CANCELLED);
        visitRepository.saveAndFlush(visit);
        notifyOther(visit, userId, "Visit cancelled",
                me.getFullName() + " cancelled the visit for \"" + visit.getProperty().getTitle() + "\"");
        return VisitResponse.from(visit, userId);
    }

    private VisitRequest loadParticipantVisit(Long userId, Long visitId) {
        return visitRepository.findByIdWithDetails(visitId)
                .filter(v -> v.getRequester().getId().equals(userId) || v.getOwner().getId().equals(userId))
                .orElseThrow(() -> new NotFoundException(VISIT_NOT_FOUND));
    }

    private void notifyOther(VisitRequest visit, Long actorId, String title, String message) {
        Long otherId = visit.getOwner().getId().equals(actorId)
                ? visit.getRequester().getId() : visit.getOwner().getId();
        notificationService.create(otherId, NotificationType.VISIT_UPDATE, title, message, visit.getId());
    }

    private void validateTime(LocalDateTime time) {
        LocalDateTime now = LocalDateTime.now(PROPERTY_ZONE);
        if (time.isBefore(now.plusMinutes(30))) {
            throw new BadRequestException("Choose a time at least 30 minutes from now");
        }
        if (time.isAfter(now.plusDays(60))) {
            throw new BadRequestException("Choose a date within the next 60 days");
        }
    }

    private String lower(VisitStatus status) {
        return status.name().toLowerCase(Locale.ROOT);
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}