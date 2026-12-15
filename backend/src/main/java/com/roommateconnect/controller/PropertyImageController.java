package com.roommateconnect.controller;

import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.dto.PropertyResponse;
import com.roommateconnect.service.PropertyImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/properties/{propertyId}/images")
@RequiredArgsConstructor
public class PropertyImageController {

    private final PropertyImageService imageService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<PropertyResponse>> upload(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long propertyId,
            @RequestParam(value = "file", required = false) MultipartFile file) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success(
                "Photo added", imageService.addImage(userId, propertyId, file)));
    }

    @DeleteMapping("/{imageId}")
    public ResponseEntity<ApiResponse<PropertyResponse>> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long propertyId,
            @PathVariable Long imageId) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success(
                "Photo removed", imageService.deleteImage(userId, propertyId, imageId)));
    }
}