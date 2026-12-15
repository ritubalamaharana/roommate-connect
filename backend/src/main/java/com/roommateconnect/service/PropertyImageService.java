package com.roommateconnect.service;

import com.roommateconnect.dto.PropertyResponse;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.PropertyImage;
import com.roommateconnect.entity.VerificationStatus;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.PropertyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Service
@RequiredArgsConstructor
public class PropertyImageService {

    private static final int MAX_IMAGES_PER_PROPERTY = 10;
    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;

    private final ActiveUserService activeUserService;
    private final PropertyService propertyService;
    private final PropertyRepository propertyRepository;
    private final ImageStorageService imageStorageService;

    @Transactional
    public PropertyResponse addImage(Long userId, Long propertyId, MultipartFile file) {
        activeUserService.loadActiveUser(userId);
        Property property = propertyService.loadOwnedProperty(userId, propertyId);

        byte[] bytes = readAndValidate(file);

        if (property.getImages().size() >= MAX_IMAGES_PER_PROPERTY) {
            throw new BadRequestException("A listing can have at most " + MAX_IMAGES_PER_PROPERTY + " photos");
        }

        ImageStorageService.StoredImage stored =
                imageStorageService.upload(bytes, "roommate-connect/properties/" + propertyId);

        int nextOrder = property.getImages().stream()
                .mapToInt(PropertyImage::getDisplayOrder)
                .max()
                .orElse(-1) + 1;

        PropertyImage image = new PropertyImage();
        image.setImageUrl(stored.url());
        image.setPublicId(stored.publicId());
        image.setDisplayOrder(nextOrder);
        property.addImage(image);
        resetVerificationIfNeeded(property);

        try {
            propertyRepository.saveAndFlush(property);
        } catch (RuntimeException ex) {
            imageStorageService.deleteQuietly(stored.publicId());
            throw ex;
        }

        return PropertyResponse.from(property, true);
    }

    @Transactional
    public PropertyResponse deleteImage(Long userId, Long propertyId, Long imageId) {
        activeUserService.loadActiveUser(userId);
        Property property = propertyService.loadOwnedProperty(userId, propertyId);

        PropertyImage image = property.getImages().stream()
                .filter(i -> i.getId().equals(imageId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Image not found"));

        String publicId = image.getPublicId();
        property.getImages().remove(image);
        resetVerificationIfNeeded(property);
        propertyRepository.saveAndFlush(property);

        imageStorageService.deleteQuietly(publicId);

        return PropertyResponse.from(property, true);
    }


    private byte[] readAndValidate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Photo file is required");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BadRequestException("Photo must be at most 5 MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("The uploaded file could not be read");
        }

        if (ImageFileValidator.detectContentType(bytes) == null) {
            throw new BadRequestException("Only JPEG, PNG or WEBP images are allowed");
        }
        return bytes;
    }

    private void resetVerificationIfNeeded(Property property) {
        if (property.getVerificationStatus() == VerificationStatus.VERIFIED) {
            property.setVerificationStatus(VerificationStatus.UNVERIFIED);
        }
    }
}