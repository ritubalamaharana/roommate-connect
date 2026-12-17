package com.roommateconnect.controller;

import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.dto.MatchDetailResponse;
import com.roommateconnect.dto.MatchSummary;
import com.roommateconnect.dto.PageResponse;
import com.roommateconnect.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/matches")
@RequiredArgsConstructor
public class MatchController {

    private final RecommendationService recommendationService;

    @GetMapping("/recommendations")
    public ResponseEntity<ApiResponse<PageResponse<MatchSummary>>> recommendations(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") double minScore,
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success(
                "Recommendations", recommendationService.recommendations(userId, minScore, city, page, size)));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<MatchDetailResponse>> details(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long userId) {
        Long viewerId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success(
                "Match details", recommendationService.details(viewerId, userId)));
    }
}