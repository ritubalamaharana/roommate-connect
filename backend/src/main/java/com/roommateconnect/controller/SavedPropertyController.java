package com.roommateconnect.controller;

import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.dto.PropertySummary;
import com.roommateconnect.entity.SavedProperty;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.PropertyRepository;
import com.roommateconnect.repository.SavedPropertyRepository;
import com.roommateconnect.service.ActiveUserService;
import com.roommateconnect.service.PropertyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/saved")
@RequiredArgsConstructor
public class SavedPropertyController {

    private final SavedPropertyRepository saved;
    private final PropertyRepository properties;
    private final PropertyService propertyService;
    private final ActiveUserService activeUserService;

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PropertySummary>>> list(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        activeUserService.loadActiveUser(userId);
        List<PropertySummary> items = saved.findByUserIdOrderByIdDesc(userId).stream()
                .flatMap(s -> properties.findById(s.getPropertyId()).stream())
                .filter(p -> propertyService.canView(userId, p))
                .map(p -> PropertySummary.from(p, 0, List.of()))
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Saved homes", items));
    }

    @PutMapping("/{propertyId}")
    @Transactional
    public ResponseEntity<ApiResponse<Void>> save(@AuthenticationPrincipal Jwt jwt,
                                                  @PathVariable Long propertyId) {
        Long userId = Long.valueOf(jwt.getSubject());
        activeUserService.loadActiveUser(userId);
        if (properties.findById(propertyId).filter(p -> propertyService.canView(userId, p)).isEmpty()) {
            throw new NotFoundException("Property not found");
        }
        if (saved.findByUserIdAndPropertyId(userId, propertyId).isEmpty()) {
            SavedProperty item = new SavedProperty();
            item.setUserId(userId);
            item.setPropertyId(propertyId);
            saved.save(item);
        }
        return ResponseEntity.ok(ApiResponse.<Void>success("Saved", null));
    }

    @DeleteMapping("/{propertyId}")
    @Transactional
    public ResponseEntity<ApiResponse<Void>> unsave(@AuthenticationPrincipal Jwt jwt,
                                                    @PathVariable Long propertyId) {
        saved.findByUserIdAndPropertyId(Long.valueOf(jwt.getSubject()), propertyId)
                .ifPresent(saved::delete);
        return ResponseEntity.ok(ApiResponse.<Void>success("Removed", null));
    }
}