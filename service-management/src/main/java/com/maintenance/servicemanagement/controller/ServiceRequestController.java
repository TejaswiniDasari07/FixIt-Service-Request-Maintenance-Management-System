package com.maintenance.servicemanagement.controller;

import com.maintenance.servicemanagement.dto.AiReviewRequestDto;
import com.maintenance.servicemanagement.dto.AssignTechnicianRequestDto;
import com.maintenance.servicemanagement.dto.MaintenanceNotesDto;
import com.maintenance.servicemanagement.dto.ServiceRequestInputDto;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.entity.User;
import com.maintenance.servicemanagement.service.AuthService;
import com.maintenance.servicemanagement.service.ServiceRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class ServiceRequestController {

    private final ServiceRequestService service;
    private final AuthService authService;

    public ServiceRequestController(ServiceRequestService service, AuthService authService) {
        this.service = service;
        this.authService = authService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<ServiceRequest> createRequest(
            @Valid @RequestBody ServiceRequestInputDto request,
            @AuthenticationPrincipal Jwt jwt) {
        User currentUser = authService.getUserByEmail(jwt.getSubject());
        ServiceRequest saved = service.createRequest(request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping
    public ResponseEntity<List<ServiceRequest>> getAllRequests(@AuthenticationPrincipal Jwt jwt) {
        User currentUser = authService.getUserByEmail(jwt.getSubject());
        return ResponseEntity.ok(service.getRequestsForUser(currentUser));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ServiceRequest> getRequestById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        User currentUser = authService.getUserByEmail(jwt.getSubject());
        return ResponseEntity.ok(service.getRequestById(id, currentUser));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ServiceRequest> updateRequest(
            @PathVariable Long id,
            @Valid @RequestBody ServiceRequestInputDto request,
            @AuthenticationPrincipal Jwt jwt) {
        User currentUser = authService.getUserByEmail(jwt.getSubject());
        return ResponseEntity.ok(service.updateRequest(id, request, currentUser));
    }

    @PutMapping("/{id}/notes")
    @PreAuthorize("hasAnyRole('ADMIN', 'TECHNICIAN')")
    public ResponseEntity<ServiceRequest> updateMaintenanceNotes(
            @PathVariable Long id,
            @Valid @RequestBody MaintenanceNotesDto dto,
            @AuthenticationPrincipal Jwt jwt) {
        User currentUser = authService.getUserByEmail(jwt.getSubject());
        return ResponseEntity.ok(
                service.updateMaintenanceNotes(id, dto.getMaintenanceNotes(), currentUser)
        );
    }

    @PutMapping("/{id}/ai-review")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServiceRequest> reviewAiSuggestion(
            @PathVariable Long id,
            @Valid @RequestBody AiReviewRequestDto dto,
            @AuthenticationPrincipal Jwt jwt) {
        User adminUser = authService.getUserByEmail(jwt.getSubject());
        return ResponseEntity.ok(service.reviewAiSuggestion(id, dto, adminUser));
    }

    @PutMapping("/{requestId}/assign/{technicianId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServiceRequest> assignTechnician(
            @PathVariable Long requestId,
            @PathVariable Long technicianId,
            @Valid @RequestBody(required = false) AssignTechnicianRequestDto options) {
        return ResponseEntity.ok(service.assignTechnician(requestId, technicianId, options));
    }

    @PutMapping("/{requestId}/unassign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServiceRequest> unassignTechnician(
            @PathVariable Long requestId) {
        return ResponseEntity.ok(service.unassignTechnician(requestId));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<String> deleteRequest(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        User currentUser = authService.getUserByEmail(jwt.getSubject());
        service.deleteRequest(id, currentUser);
        return ResponseEntity.ok("Service request deleted successfully");
    }
}
