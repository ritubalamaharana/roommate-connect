package com.roommateconnect.service;

import com.roommateconnect.dto.AvailabilityRequest;
import com.roommateconnect.dto.PropertyRequest;
import com.roommateconnect.dto.PropertyResponse;
import com.roommateconnect.dto.RoomRequest;
import com.roommateconnect.entity.AccountStatus;
import com.roommateconnect.entity.AvailabilityStatus;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.Role;
import com.roommateconnect.entity.Room;
import com.roommateconnect.entity.RoomStatus;
import com.roommateconnect.entity.User;
import com.roommateconnect.entity.UserRole;
import com.roommateconnect.entity.VerificationStatus;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.ForbiddenException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.PropertyRepository;
import com.roommateconnect.repository.UserBlockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PropertyService {

    private static final String NOT_FOUND_MESSAGE = "Property not found";

    private final ActiveUserService activeUserService;
    private final PropertyRepository propertyRepository;
    private final UserBlockRepository blockRepository;

    @Transactional
    public PropertyResponse createProperty(Long userId, PropertyRequest request) {
        User user = activeUserService.loadActiveUser(userId);
        requireListingRights(user);
        validateBusinessRules(request);

        Property property = new Property();
        property.setOwner(user);
        applyFields(property, request);
        replaceRooms(property, request);

        propertyRepository.save(property);
        return PropertyResponse.from(property, true);
    }

    @Transactional(readOnly = true)
    public PropertyResponse getProperty(Long viewerId, Long propertyId) {
        activeUserService.loadActiveUser(viewerId);

        Property property = propertyRepository.findByIdAndDeletedAtIsNull(propertyId)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));

        boolean isOwner = property.getOwner().getId().equals(viewerId);
        if (!canView(viewerId, property)) {
            throw new NotFoundException(NOT_FOUND_MESSAGE);
        }

        return PropertyResponse.from(property, isOwner);
    }

    @Transactional(readOnly = true)
    public List<PropertyResponse> getMyListings(Long userId) {
        activeUserService.loadActiveUser(userId);

        return propertyRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId).stream()
                .map(property -> PropertyResponse.from(property, true))
                .toList();
    }

    @Transactional
    public PropertyResponse updateProperty(Long userId, Long propertyId, PropertyRequest request) {
        activeUserService.loadActiveUser(userId);
        Property property = loadOwnedProperty(userId, propertyId);
        validateBusinessRules(request);

        applyFields(property, request);
        replaceRooms(property, request);

        if (property.getVerificationStatus() == VerificationStatus.VERIFIED) {
            property.setVerificationStatus(VerificationStatus.UNVERIFIED);
        }

        property.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));

        propertyRepository.saveAndFlush(property);
        return PropertyResponse.from(property, true);
    }

    @Transactional
    public void deleteProperty(Long userId, Long propertyId) {
        activeUserService.loadActiveUser(userId);
        Property property = loadOwnedProperty(userId, propertyId);

        property.setDeletedAt(LocalDateTime.now(ZoneOffset.UTC));
        propertyRepository.saveAndFlush(property);
    }

    @Transactional
    public PropertyResponse updateAvailability(Long userId, Long propertyId, AvailabilityRequest request) {
        activeUserService.loadActiveUser(userId);
        Property property = loadOwnedProperty(userId, propertyId);

        property.setAvailabilityStatus(request.availabilityStatus());
        propertyRepository.saveAndFlush(property);
        return PropertyResponse.from(property, true);
    }

    Property loadOwnedProperty(Long userId, Long propertyId) {
        Property property = propertyRepository.findByIdAndDeletedAtIsNull(propertyId)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));

        if (!property.getOwner().getId().equals(userId)) {
            if (visibleToOthers(property)) {
                throw new ForbiddenException("You can only change your own listings");
            }
            throw new NotFoundException(NOT_FOUND_MESSAGE);
        }
        return property;
    }

    private void requireListingRights(User user) {
        boolean allowedRole = user.getRoles().stream()
                .map(UserRole::getRole)
                .anyMatch(role -> role == Role.OWNER || role == Role.TENANT);

        if (!allowedRole) {
            throw new ForbiddenException(
                    "Only owners and tenants can publish listings. Add the OWNER or TENANT role first");
        }
        if (!user.isEmailVerified()) {
            throw new ForbiddenException("Verify your email before publishing a listing");
        }
    }

    public boolean canView(Long viewerId, Property property) {
        if (property.getDeletedAt() != null) {
            return false;
        }
        Long ownerId = property.getOwner().getId();
        if (ownerId.equals(viewerId)) {
            return true;
        }
        return visibleToOthers(property)
                && !blockRepository.existsByBlockerIdAndBlockedId(viewerId, ownerId)
                && !blockRepository.existsByBlockerIdAndBlockedId(ownerId, viewerId);
    }

    boolean visibleToOthers(Property property) {
        boolean ownerActive = property.getOwner().getAccountStatus() == AccountStatus.ACTIVE;
        boolean shownStatus = property.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE
                || property.getAvailabilityStatus() == AvailabilityStatus.FILLED;
        boolean notRejected = property.getVerificationStatus() != VerificationStatus.REJECTED;
        return ownerActive && shownStatus && notRejected;
    }

    private void validateBusinessRules(PropertyRequest request) {
        if ((request.latitude() == null) != (request.longitude() == null)) {
            throw new BadRequestException("Provide both latitude and longitude, or neither");
        }

        if (request.rooms() != null) {
            for (int i = 0; i < request.rooms().size(); i++) {
                RoomRequest room = request.rooms().get(i);
                if (room.availableBeds() > room.totalBeds()) {
                    throw new BadRequestException(
                            "Room " + (i + 1) + ": available beds cannot be more than total beds");
                }
            }
        }
    }

    private void applyFields(Property property, PropertyRequest request) {
        property.setTitle(request.title().trim());
        property.setDescription(clean(request.description()));
        property.setCity(request.city().trim());
        property.setLocality(request.locality().trim());
        property.setApproximateAddress(clean(request.approximateAddress()));
        property.setLatitude(request.latitude());
        property.setLongitude(request.longitude());
        property.setMonthlyRent(request.monthlyRent());
        property.setDeposit(request.deposit());
        property.setPropertyType(request.propertyType());
        property.setAvailableFrom(request.availableFrom());

        property.getAmenities().clear();
        if (request.amenities() != null) {
            property.getAmenities().addAll(request.amenities());
        }
    }

    private void replaceRooms(Property property, PropertyRequest request) {
        property.getRooms().clear();
        if (request.rooms() != null) {
            for (RoomRequest roomRequest : request.rooms()) {
                property.addRoom(buildRoom(roomRequest));
            }
        }
    }

    private Room buildRoom(RoomRequest request) {
        Room room = new Room();
        room.setRoomType(request.roomType());
        room.setTotalBeds(request.totalBeds());
        room.setAvailableBeds(request.availableBeds());
        room.setMonthlyRentPerBed(request.monthlyRentPerBed());
        room.setStatus(request.availableBeds() == 0 ? RoomStatus.FULL : RoomStatus.AVAILABLE);
        return room;
    }

    private String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}