package com.roommateconnect.controller;

import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.dto.VisitCreateRequest;
import com.roommateconnect.dto.VisitRescheduleRequest;
import com.roommateconnect.dto.VisitResponse;
import com.roommateconnect.dto.VisitRole;
import com.roommateconnect.entity.VisitStatus;
import com.roommateconnect.service.VisitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/visits")
@RequiredArgsConstructor
public class VisitController {

    private final VisitService visitService;

    @PostMapping
    public ResponseEntity<ApiResponse<VisitResponse>> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody VisitCreateRequest request) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Visit requested", visitService.create(userId, request)));
    }

    @GetMapping("/my-requests")
    public ResponseEntity<ApiResponse<List<VisitResponse>>> myRequests(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "ALL") VisitRole role,
            @RequestParam(required = false) VisitStatus status) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Visit requests", visitService.myRequests(userId, role, status)));
    }

    @PatchMapping("/{id}/accept")
    public ResponseEntity<ApiResponse<VisitResponse>> accept(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Visit accepted", visitService.accept(userId, id)));
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<VisitResponse>> reject(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Visit rejected", visitService.reject(userId, id)));
    }

    @PatchMapping("/{id}/reschedule")
    public ResponseEntity<ApiResponse<VisitResponse>> reschedule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody VisitRescheduleRequest request) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success(
                "Visit rescheduled", visitService.reschedule(userId, id, request.proposedDateTime())));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<VisitResponse>> cancel(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Visit cancelled", visitService.cancel(userId, id)));
    }
}