package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.dto.ServiceRequestInputDto;
import com.maintenance.servicemanagement.entity.Role;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.entity.User;
import com.maintenance.servicemanagement.exception.ForbiddenException;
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
    private static final String STATUS_CANCELLED = "CANCELLED";

    private final ServiceRequestRepository repository;
    private final TechnicianService technicianService;

    public ServiceRequestService(
            ServiceRequestRepository repository,
            TechnicianService technicianService) {
        this.repository = repository;
        this.technicianService = technicianService;
    }

    @Transactional
    public ServiceRequest createRequest(ServiceRequestInputDto dto, User currentUser) {
        if (currentUser.getRole() == Role.TECHNICIAN) {
            throw new ForbiddenException("Technicians cannot create new service requests.");
        }

        ServiceRequest request = new ServiceRequest();
        request.setTitle(dto.getTitle().trim());
        request.setDescription(dto.getDescription().trim());
        request.setLocation(dto.getLocation().trim());
        request.setPriority(normalizeOrDefault(dto.getPriority(), DEFAULT_PRIORITY));
        request.setStatus(DEFAULT_STATUS);
        request.setCreatedBy(currentUser);

        Technician assignedTechnician = null;
        if (currentUser.getRole() == Role.ADMIN && dto.getTechnicianId() != null) {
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
    public List<ServiceRequest> getRequestsForUser(User currentUser) {
        return switch (currentUser.getRole()) {
            case ADMIN -> repository.findAll();
            case USER -> repository.findByCreatedById(currentUser.getId());
            case TECHNICIAN -> repository.findByAssignedTechnicianUserId(currentUser.getId());
        };
    }

    @Transactional(readOnly = true)
    public ServiceRequest getRequestById(Long id, User currentUser) {
        ServiceRequest request = findByIdOrThrow(id);
        enforceReadAccess(request, currentUser);
        return request;
    }

    @Transactional
    public ServiceRequest updateRequest(Long id, ServiceRequestInputDto dto, User currentUser) {
        ServiceRequest existingRequest = findByIdOrThrow(id);

        return switch (currentUser.getRole()) {
            case ADMIN -> updateAsAdmin(existingRequest, dto);
            case USER -> updateAsUser(existingRequest, dto, currentUser);
            case TECHNICIAN -> updateAsTechnician(existingRequest, dto, currentUser);
        };
    }

    @Transactional
    public ServiceRequest updateMaintenanceNotes(Long id, String maintenanceNotes, User currentUser) {
        ServiceRequest existingRequest = findByIdOrThrow(id);

        if (currentUser.getRole() == Role.TECHNICIAN) {
            enforceAssignedTechnician(existingRequest, currentUser);
        } else if (currentUser.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only assigned technicians or admins can update maintenance notes.");
        }

        existingRequest.setMaintenanceNotes(
                maintenanceNotes != null ? maintenanceNotes.trim() : null
        );
        return repository.saveAndFlush(existingRequest);
    }

    @Transactional
    public ServiceRequest assignTechnician(Long requestId, Long technicianId) {
        ServiceRequest request = findByIdOrThrow(requestId);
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
        ServiceRequest request = findByIdOrThrow(requestId);
        Technician oldTechnician = request.getTechnician();

        request.setTechnician(null);
        ServiceRequest savedRequest = repository.saveAndFlush(request);

        if (oldTechnician != null) {
            technicianService.updateTechnicianAvailability(oldTechnician);
        }

        return savedRequest;
    }

    @Transactional
    public void deleteRequest(Long id, User currentUser) {
        ServiceRequest request = findByIdOrThrow(id);

        if (currentUser.getRole() == Role.USER) {
            enforceOwner(request, currentUser);
            String currentStatus = normalizeOrDefault(request.getStatus(), DEFAULT_STATUS);
            if (!DEFAULT_STATUS.equals(currentStatus) && !STATUS_CANCELLED.equals(currentStatus)) {
                throw new ForbiddenException(
                        "You can only delete requests that are PENDING or CANCELLED."
                );
            }
        } else if (currentUser.getRole() != Role.ADMIN) {
            throw new ForbiddenException("You do not have permission to delete service requests.");
        }

        Technician assignedTechnician = request.getTechnician();
        repository.delete(request);
        repository.flush();

        if (assignedTechnician != null) {
            technicianService.updateTechnicianAvailability(assignedTechnician);
        }
    }

    private ServiceRequest updateAsAdmin(ServiceRequest existingRequest, ServiceRequestInputDto dto) {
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

        if (dto.getMaintenanceNotes() != null) {
            existingRequest.setMaintenanceNotes(dto.getMaintenanceNotes().trim());
        }

        if (Boolean.TRUE.equals(dto.getUnassignTechnician())) {
            existingRequest.setTechnician(null);
        } else if (dto.getTechnicianId() != null) {
            Technician newTechnician = technicianService.getTechnicianById(dto.getTechnicianId());
            existingRequest.setTechnician(newTechnician);
        }

        ServiceRequest savedRequest = repository.saveAndFlush(existingRequest);
        refreshAffectedTechnicians(oldTechnician, savedRequest.getTechnician());
        return savedRequest;
    }

    private ServiceRequest updateAsUser(
            ServiceRequest existingRequest, ServiceRequestInputDto dto, User currentUser) {
        enforceOwner(existingRequest, currentUser);

        String currentStatus = normalizeOrDefault(existingRequest.getStatus(), DEFAULT_STATUS);
        if (!DEFAULT_STATUS.equals(currentStatus)) {
            throw new ForbiddenException("Only PENDING requests can be edited or cancelled.");
        }

        String requestedStatus = normalizeOrDefault(dto.getStatus(), currentStatus);
        if (!DEFAULT_STATUS.equals(requestedStatus) && !STATUS_CANCELLED.equals(requestedStatus)) {
            throw new ForbiddenException("Users can only keep a request PENDING or mark it CANCELLED.");
        }

        existingRequest.setTitle(dto.getTitle().trim());
        existingRequest.setDescription(dto.getDescription().trim());
        existingRequest.setLocation(dto.getLocation().trim());
        existingRequest.setPriority(normalizeOrDefault(
                dto.getPriority(),
                existingRequest.getPriority() != null ? existingRequest.getPriority() : DEFAULT_PRIORITY
        ));
        existingRequest.setStatus(requestedStatus);

        Technician assignedTechnician = existingRequest.getTechnician();
        ServiceRequest savedRequest = repository.saveAndFlush(existingRequest);

        if (assignedTechnician != null && STATUS_CANCELLED.equals(requestedStatus)) {
            technicianService.updateTechnicianAvailability(assignedTechnician);
        }

        return savedRequest;
    }

    private ServiceRequest updateAsTechnician(
            ServiceRequest existingRequest, ServiceRequestInputDto dto, User currentUser) {
        enforceAssignedTechnician(existingRequest, currentUser);

        String currentStatus = normalizeOrDefault(existingRequest.getStatus(), DEFAULT_STATUS);
        String targetStatus = normalizeOrDefault(dto.getStatus(), currentStatus);
        if (STATUS_CANCELLED.equals(targetStatus)) {
            throw new ForbiddenException("Technicians cannot cancel service requests.");
        }

        existingRequest.setStatus(targetStatus);
        if (dto.getMaintenanceNotes() != null) {
            existingRequest.setMaintenanceNotes(dto.getMaintenanceNotes().trim());
        }

        ServiceRequest savedRequest = repository.saveAndFlush(existingRequest);
        if (savedRequest.getTechnician() != null) {
            technicianService.updateTechnicianAvailability(savedRequest.getTechnician());
        }
        return savedRequest;
    }

    private void refreshAffectedTechnicians(Technician oldTechnician, Technician currentTechnician) {
        if (oldTechnician != null
                && (currentTechnician == null || !oldTechnician.getId().equals(currentTechnician.getId()))) {
            technicianService.updateTechnicianAvailability(oldTechnician);
        }
        if (currentTechnician != null) {
            technicianService.updateTechnicianAvailability(currentTechnician);
        }
    }

    private ServiceRequest findByIdOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service request not found: " + id));
    }

    private void enforceReadAccess(ServiceRequest request, User currentUser) {
        if (currentUser.getRole() == Role.ADMIN) {
            return;
        }
        if (currentUser.getRole() == Role.USER) {
            enforceOwner(request, currentUser);
            return;
        }
        enforceAssignedTechnician(request, currentUser);
    }

    private void enforceOwner(ServiceRequest request, User currentUser) {
        if (request.getCreatedBy() == null
                || !request.getCreatedBy().getId().equals(currentUser.getId())) {
            throw new ForbiddenException("You can only access your own service requests.");
        }
    }

    private void enforceAssignedTechnician(ServiceRequest request, User currentUser) {
        Technician technician = request.getTechnician();
        if (technician == null
                || technician.getUser() == null
                || !technician.getUser().getId().equals(currentUser.getId())) {
            throw new ForbiddenException("You can only access service requests assigned to you.");
        }
    }

    private String normalizeOrDefault(String value, String defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }
}
