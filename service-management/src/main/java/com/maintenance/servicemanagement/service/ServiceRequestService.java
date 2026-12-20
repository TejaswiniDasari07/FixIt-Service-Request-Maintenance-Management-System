
package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.entity.Technician;

import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import com.maintenance.servicemanagement.repository.TechnicianRepository;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ServiceRequestService {

    private final ServiceRequestRepository repository;
    private final TechnicianRepository technicianRepository;

    public ServiceRequestService(
            ServiceRequestRepository repository,
            TechnicianRepository technicianRepository) {

        this.repository = repository;
        this.technicianRepository = technicianRepository;
    }

    // Create a new service request
    public ServiceRequest createRequest(ServiceRequest request) {

        ServiceRequest savedRequest = repository.save(request);

        if (savedRequest.getTechnician() != null) {
            updateTechnicianAvailability(savedRequest.getTechnician());
        }

        return savedRequest;
    }

    // Get all service requests
    public List<ServiceRequest> getAllRequests() {
        return repository.findAll();
    }

    // Get request by ID
    public ServiceRequest getRequestById(Long id) {
        return repository.findById(id)
                .orElseThrow(() ->
                    new RuntimeException("Service request not found: " + id));
    }

    // Update an existing request
    public ServiceRequest updateRequest(
            Long id,
            ServiceRequest updatedRequest) {

        ServiceRequest existingRequest = getRequestById(id);

        existingRequest.setTitle(updatedRequest.getTitle());
        existingRequest.setDescription(updatedRequest.getDescription());
        existingRequest.setLocation(updatedRequest.getLocation());
        existingRequest.setPriority(updatedRequest.getPriority());
        existingRequest.setStatus(updatedRequest.getStatus());

        ServiceRequest savedRequest = repository.save(existingRequest);

        // Recalculate availability after status changes
        if (savedRequest.getTechnician() != null) {
            updateTechnicianAvailability(savedRequest.getTechnician());
        }

        return savedRequest;
    }

    // Assign technician to service request
    public ServiceRequest assignTechnician(
            Long requestId,
            Long technicianId) {

        ServiceRequest request = getRequestById(requestId);

        Technician oldTechnician = request.getTechnician();

        Technician newTechnician = technicianRepository.findById(technicianId)
                .orElseThrow(() ->
                    new RuntimeException("Technician not found: " + technicianId));

        request.setTechnician(newTechnician);

        ServiceRequest savedRequest = repository.save(request);

        // Recalculate old technician availability after reassignment
        if (oldTechnician != null
                && !oldTechnician.getId().equals(newTechnician.getId())) {
            updateTechnicianAvailability(oldTechnician);
        }

        // Recalculate new technician availability
        updateTechnicianAvailability(newTechnician);

        return savedRequest;
    }

    // Remove technician assignment
    public ServiceRequest unassignTechnician(Long requestId) {

        ServiceRequest request = getRequestById(requestId);

        Technician oldTechnician = request.getTechnician();

        request.setTechnician(null);

        ServiceRequest savedRequest = repository.save(request);

        // Recalculate previous technician availability
        if (oldTechnician != null) {
            updateTechnicianAvailability(oldTechnician);
        }

        return savedRequest;
    }

    // Delete a request
    public void deleteRequest(Long id) {

        ServiceRequest request = getRequestById(id);

        Technician assignedTechnician = request.getTechnician();

        repository.delete(request);

        // Recalculate technician availability after deletion
        if (assignedTechnician != null) {
            updateTechnicianAvailability(assignedTechnician);
        }
    }

    // Automatically calculate technician availability
    private void updateTechnicianAvailability(Technician technician) {

        boolean hasActiveRequests = repository.findAll()
                .stream()
                .anyMatch(request ->
                        request.getTechnician() != null
                        && request.getTechnician().getId().equals(technician.getId())
                        && !"COMPLETED".equalsIgnoreCase(request.getStatus())
                );

        if (hasActiveRequests) {
            technician.setAvailability("BUSY");
        } else {
            technician.setAvailability("AVAILABLE");
        }

        technicianRepository.save(technician);
    }
}
