package com.roommateconnect.controller;

import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.dto.AvailabilityRequest;
import com.roommateconnect.dto.PropertyRequest;
import com.roommateconnect.dto.PropertyResponse;
import com.roommateconnect.service.PropertyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/properties")
@RequiredArgsConstructor
public class PropertyController {

    private final PropertyService propertyService;

    @PostMapping
    public ResponseEntity<ApiResponse<PropertyResponse>> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PropertyRequest request) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Listing created", propertyService.createProperty(userId, request)));
    }

    @GetMapping("/my-listings")
    public ResponseEntity<ApiResponse<List<PropertyResponse>>> myListings(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("My listings", propertyService.getMyListings(userId)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PropertyResponse>> get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        Long viewerId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Property", propertyService.getProperty(viewerId, id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<PropertyResponse>> update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody PropertyRequest request) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(
                ApiResponse.success("Listing updated", propertyService.updateProperty(userId, id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        Long userId = Long.valueOf(jwt.getSubject());
        propertyService.deleteProperty(userId, id);
        return ResponseEntity.ok(ApiResponse.<Void>success("Listing deleted", null));
    }

    @PatchMapping("/{id}/availability")
    public ResponseEntity<ApiResponse<PropertyResponse>> updateAvailability(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody AvailabilityRequest request) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success(
                "Availability updated", propertyService.updateAvailability(userId, id, request)));
    }
}