package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.dto.ServiceRequestInputDto;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.exception.ResourceNotFoundException;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class ServiceRequestService {

    private static final String DEFAULT_PRIORITY = "MEDIUM";
    private static final String DEFAULT_STATUS = "PENDING";

    private final ServiceRequestRepository repository;
    private final TechnicianService technicianService;

    public ServiceRequestService(
            ServiceRequestRepository repository,
            TechnicianService technicianService) {
        this.repository = repository;
        this.technicianService = technicianService;
    }

    @Transactional
    public ServiceRequest createRequest(ServiceRequestInputDto dto) {
        ServiceRequest request = new ServiceRequest();
        request.setTitle(dto.getTitle().trim());
        request.setDescription(dto.getDescription().trim());
        request.setLocation(dto.getLocation().trim());
        request.setPriority(normalizeOrDefault(dto.getPriority(), DEFAULT_PRIORITY));
        request.setStatus(normalizeOrDefault(dto.getStatus(), DEFAULT_STATUS));

        Technician assignedTechnician = null;
        if (dto.getTechnicianId() != null) {
            assignedTechnician = technicianService.getTechnicianById(dto.getTechnicianId());
            request.setTechnician(assignedTechnician);
        }

        ServiceRequest savedRequest = repository.saveAndFlush(request);

        if (assignedTechnician != null) {
            technicianService.updateTechnicianAvailability(assignedTechnician);
        }

        return savedRequest;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> getAllRequests() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public ServiceRequest getRequestById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service request not found: " + id));
    }

    @Transactional
    public ServiceRequest updateRequest(Long id, ServiceRequestInputDto dto) {
        ServiceRequest existingRequest = getRequestById(id);
        Technician oldTechnician = existingRequest.getTechnician();

        existingRequest.setTitle(dto.getTitle().trim());
        existingRequest.setDescription(dto.getDescription().trim());
        existingRequest.setLocation(dto.getLocation().trim());
        existingRequest.setPriority(normalizeOrDefault(
                dto.getPriority(),
                existingRequest.getPriority() != null ? existingRequest.getPriority() : DEFAULT_PRIORITY
        ));
        existingRequest.setStatus(normalizeOrDefault(
                dto.getStatus(),
                existingRequest.getStatus() != null ? existingRequest.getStatus() : DEFAULT_STATUS
        ));

        // Atomic optional technician reassignment or explicit unassignment
        if (Boolean.TRUE.equals(dto.getUnassignTechnician())) {
            existingRequest.setTechnician(null);
        } else if (dto.getTechnicianId() != null) {
            Technician newTechnician = technicianService.getTechnicianById(dto.getTechnicianId());
            existingRequest.setTechnician(newTechnician);
        }

        ServiceRequest savedRequest = repository.saveAndFlush(existingRequest);
        Technician currentTechnician = savedRequest.getTechnician();

        if (oldTechnician != null
                && (currentTechnician == null || !oldTechnician.getId().equals(currentTechnician.getId()))) {
            technicianService.updateTechnicianAvailability(oldTechnician);
        }

        if (currentTechnician != null) {
            technicianService.updateTechnicianAvailability(currentTechnician);
        }

        return savedRequest;
    }

    @Transactional
    public ServiceRequest assignTechnician(Long requestId, Long technicianId) {
        ServiceRequest request = getRequestById(requestId);
        Technician oldTechnician = request.getTechnician();
        Technician newTechnician = technicianService.getTechnicianById(technicianId);

        request.setTechnician(newTechnician);
        ServiceRequest savedRequest = repository.saveAndFlush(request);

        if (oldTechnician != null && !oldTechnician.getId().equals(newTechnician.getId())) {
            technicianService.updateTechnicianAvailability(oldTechnician);
        }

        technicianService.updateTechnicianAvailability(newTechnician);
        return savedRequest;
    }

    @Transactional
    public ServiceRequest unassignTechnician(Long requestId) {
        ServiceRequest request = getRequestById(requestId);
        Technician oldTechnician = request.getTechnician();

        request.setTechnician(null);
        ServiceRequest savedRequest = repository.saveAndFlush(request);

        if (oldTechnician != null) {
            technicianService.updateTechnicianAvailability(oldTechnician);
        }

        return savedRequest;
    }

    @Transactional
    public void deleteRequest(Long id) {
        ServiceRequest request = getRequestById(id);
        Technician assignedTechnician = request.getTechnician();

        repository.delete(request);
        repository.flush();

        if (assignedTechnician != null) {
            technicianService.updateTechnicianAvailability(assignedTechnician);
        }
    }

    private String normalizeOrDefault(String value, String defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }
}
