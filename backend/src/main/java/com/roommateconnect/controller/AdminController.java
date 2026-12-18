package com.roommateconnect.controller;

import com.roommateconnect.dto.AdminListingResponse;
import com.roommateconnect.dto.AdminReportResponse;
import com.roommateconnect.dto.AdminStatsResponse;
import com.roommateconnect.dto.AdminUserResponse;
import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.dto.PageResponse;
import com.roommateconnect.entity.AccountStatus;
import com.roommateconnect.entity.ReportStatus;
import com.roommateconnect.entity.Role;
import com.roommateconnect.entity.VerificationStatus;
import com.roommateconnect.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<AdminStatsResponse>> stats(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(ApiResponse.success("Platform statistics", adminService.stats(id(jwt))));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<PageResponse<AdminUserResponse>>> users(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success("Users",
                adminService.listUsers(id(jwt), status, role, q, page, size)));
    }

    @PatchMapping("/users/{id}/suspend")
    public ResponseEntity<ApiResponse<AdminUserResponse>> suspend(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("User suspended", adminService.suspend(id(jwt), id)));
    }

    @PatchMapping("/users/{id}/reactivate")
    public ResponseEntity<ApiResponse<AdminUserResponse>> reactivate(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("User reactivated", adminService.reactivate(id(jwt), id)));
    }

    @GetMapping("/listings")
    public ResponseEntity<ApiResponse<PageResponse<AdminListingResponse>>> listings(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) VerificationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success("Listings",
                adminService.listListings(id(jwt), status, page, size)));
    }

    @PatchMapping("/listings/{id}/approve")
    public ResponseEntity<ApiResponse<AdminListingResponse>> approve(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Listing approved", adminService.reviewListing(id(jwt), id, true)));
    }

    @PatchMapping("/listings/{id}/reject")
    public ResponseEntity<ApiResponse<AdminListingResponse>> reject(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Listing rejected", adminService.reviewListing(id(jwt), id, false)));
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<PageResponse<AdminReportResponse>>> reports(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success("Reports",
                adminService.listReports(id(jwt), status, page, size)));
    }

    @PatchMapping("/reports/{id}/resolve")
    public ResponseEntity<ApiResponse<AdminReportResponse>> resolve(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Report resolved", adminService.handleReport(id(jwt), id, true)));
    }

    @PatchMapping("/reports/{id}/dismiss")
    public ResponseEntity<ApiResponse<AdminReportResponse>> dismiss(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Report dismissed", adminService.handleReport(id(jwt), id, false)));
    }

    private Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}