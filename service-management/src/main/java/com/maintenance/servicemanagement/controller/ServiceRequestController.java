
package com.maintenance.servicemanagement.controller;

import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.service.ServiceRequestService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
@CrossOrigin(origins = "http://localhost:5173")
public class ServiceRequestController {

    private final ServiceRequestService service;

    public ServiceRequestController(ServiceRequestService service) {
        this.service = service;
    }

    // Create request
    @PostMapping
    public ServiceRequest createRequest(@RequestBody ServiceRequest request) {
        return service.createRequest(request);
    }

    // Get all requests
    @GetMapping
    public List<ServiceRequest> getAllRequests() {
        return service.getAllRequests();
    }

    // Get request by ID
    @GetMapping("/{id}")
    public ServiceRequest getRequestById(@PathVariable Long id) {
        return service.getRequestById(id);
    }

    // Update request
    @PutMapping("/{id}")
    public ServiceRequest updateRequest(
            @PathVariable Long id,
            @RequestBody ServiceRequest request) {

        return service.updateRequest(id, request);
    }

    // Assign technician to request
    @PutMapping("/{requestId}/assign/{technicianId}")
    public ServiceRequest assignTechnician(
            @PathVariable Long requestId,
            @PathVariable Long technicianId) {

        return service.assignTechnician(requestId, technicianId);
    }

    // Remove technician assignment
    @PutMapping("/{requestId}/unassign")
    public ServiceRequest unassignTechnician(
            @PathVariable Long requestId) {

        return service.unassignTechnician(requestId);
    }

    // Delete request
    @DeleteMapping("/{id}")
    public String deleteRequest(@PathVariable Long id) {
        service.deleteRequest(id);
        return "Service request deleted successfully";
    }
}
