package com.maintenance.servicemanagement.controller;

import com.maintenance.servicemanagement.dto.ServiceRequestInputDto;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.service.ServiceRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class ServiceRequestController {

    private final ServiceRequestService service;

    public ServiceRequestController(ServiceRequestService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ServiceRequest> createRequest(
            @Valid @RequestBody ServiceRequestInputDto request) {
        ServiceRequest saved = service.createRequest(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping
    public ResponseEntity<List<ServiceRequest>> getAllRequests() {
        return ResponseEntity.ok(service.getAllRequests());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ServiceRequest> getRequestById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getRequestById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ServiceRequest> updateRequest(
            @PathVariable Long id,
            @Valid @RequestBody ServiceRequestInputDto request) {
        return ResponseEntity.ok(service.updateRequest(id, request));
    }

    @PutMapping("/{requestId}/assign/{technicianId}")
    public ResponseEntity<ServiceRequest> assignTechnician(
            @PathVariable Long requestId,
            @PathVariable Long technicianId) {
        return ResponseEntity.ok(service.assignTechnician(requestId, technicianId));
    }

    @PutMapping("/{requestId}/unassign")
    public ResponseEntity<ServiceRequest> unassignTechnician(
            @PathVariable Long requestId) {
        return ResponseEntity.ok(service.unassignTechnician(requestId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteRequest(@PathVariable Long id) {
        service.deleteRequest(id);
        return ResponseEntity.ok("Service request deleted successfully");
    }
}
