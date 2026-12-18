package com.roommateconnect.controller;

import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.dto.InvitationResponse;
import com.roommateconnect.entity.InvitationStatus;
import com.roommateconnect.service.GroupService;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/invitations")
@RequiredArgsConstructor
public class InvitationController {

    private final GroupService groupService;

    @GetMapping("/received")
    public ResponseEntity<ApiResponse<List<InvitationResponse>>> received(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) InvitationStatus status) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Invitations", groupService.receivedInvitations(userId, status)));
    }

    @PatchMapping("/{id}/accept")
    public ResponseEntity<ApiResponse<InvitationResponse>> accept(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Invitation accepted", groupService.respond(userId, id, true)));
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<InvitationResponse>> reject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Invitation rejected", groupService.respond(userId, id, false)));
    }
}