package com.roommateconnect.controller;

import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.service.BlockService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/blocks")
@RequiredArgsConstructor
public class BlockController {

    private final BlockService blockService;

    @PostMapping("/{userId}")
    public ResponseEntity<ApiResponse<Void>> block(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long userId) {
        blockService.block(Long.valueOf(jwt.getSubject()), userId);
        return ResponseEntity.ok(ApiResponse.<Void>success("User blocked", null));
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<ApiResponse<Void>> unblock(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long userId) {
        blockService.unblock(Long.valueOf(jwt.getSubject()), userId);
        return ResponseEntity.ok(ApiResponse.<Void>success("User unblocked", null));
    }
}