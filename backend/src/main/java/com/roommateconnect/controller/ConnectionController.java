package com.roommateconnect.controller;

import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.dto.ConnectionResponse;
import com.roommateconnect.dto.SendConnectionRequest;
import com.roommateconnect.entity.ConnectionStatus;
import com.roommateconnect.service.ConnectionService;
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
@RequestMapping("/api/v1/connections")
@RequiredArgsConstructor
public class ConnectionController {

    private final ConnectionService connectionService;

    @PostMapping
    public ResponseEntity<ApiResponse<ConnectionResponse>> send(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SendConnectionRequest request) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Connection request sent", connectionService.send(userId, request.receiverId())));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ConnectionResponse>>> accepted(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Connections", connectionService.accepted(userId)));
    }

    @GetMapping("/received")
    public ResponseEntity<ApiResponse<List<ConnectionResponse>>> received(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ConnectionStatus status) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Received requests", connectionService.received(userId, status)));
    }

    @GetMapping("/sent")
    public ResponseEntity<ApiResponse<List<ConnectionResponse>>> sent(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ConnectionStatus status) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Sent requests", connectionService.sent(userId, status)));
    }

    @PatchMapping("/{id}/accept")
    public ResponseEntity<ApiResponse<ConnectionResponse>> accept(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Request accepted", connectionService.respond(userId, id, true)));
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<ConnectionResponse>> reject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Request rejected", connectionService.respond(userId, id, false)));
    }
}