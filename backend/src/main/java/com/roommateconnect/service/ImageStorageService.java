package com.roommateconnect.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.roommateconnect.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class ImageStorageService {

    private static final Logger log = LoggerFactory.getLogger(ImageStorageService.class);

    public record StoredImage(String url, String publicId) {
    }

    private final Cloudinary cloudinary;

    public StoredImage upload(byte[] bytes, String folder) {
        try {
            Map<?, ?> result = cloudinary.uploader().upload(bytes, ObjectUtils.asMap(
                    "folder", folder,
                    "resource_type", "image"));

            Object url = result.get("secure_url");
            Object publicId = result.get("public_id");
            if (url == null || publicId == null) {
                throw new IllegalStateException("Cloudinary response had no url or public_id");
            }
            return new StoredImage(url.toString(), publicId.toString());
        } catch (Exception ex) {
            log.error("Image upload to Cloudinary failed: {}", ex.toString());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Image upload failed. Please try again");
        }
    }

    public void deleteQuietly(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        try {
            cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
        } catch (Exception ex) {
            log.warn("Could not delete image {} from Cloudinary: {}", publicId, ex.toString());
        }
    }
}