package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.dto.AiAnalysisResponseDto;
import com.maintenance.servicemanagement.dto.AiAnalyzeRequestDto;
import com.maintenance.servicemanagement.dto.AiReviewRequestDto;
import com.maintenance.servicemanagement.dto.AssignTechnicianRequestDto;
import com.maintenance.servicemanagement.dto.ServiceRequestInputDto;
import com.maintenance.servicemanagement.entity.AiClassificationLog;
import com.maintenance.servicemanagement.entity.Role;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.entity.User;
import com.maintenance.servicemanagement.exception.ConflictException;
import com.maintenance.servicemanagement.exception.ForbiddenException;
import com.maintenance.servicemanagement.exception.ResourceNotFoundException;
import com.maintenance.servicemanagement.dto.TechnicianRecommendationItemDto;
import com.maintenance.servicemanagement.dto.TechnicianRecommendationResponseDto;
import com.maintenance.servicemanagement.repository.AiClassificationLogRepository;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ServiceRequestService {

    private static final String DEFAULT_PRIORITY = "MEDIUM";
    private static final String DEFAULT_STATUS = "PENDING";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final Map<String, Integer> PRIORITY_RANK = Map.of(
            "LOW", 0,
            "MEDIUM", 1,
            "HIGH", 2,
            "CRITICAL", 3
    );

    private final ServiceRequestRepository repository;
    private final TechnicianService technicianService;
    private final AiIntegrationService aiIntegrationService;
    private final AiClassificationLogRepository aiLogRepository;
    private final TechnicianRecommendationService recommendationService;
    private final TechnicianRepository technicianRepository;

    public ServiceRequestService(
            ServiceRequestRepository repository,
            TechnicianService technicianService,
            AiIntegrationService aiIntegrationService,
            AiClassificationLogRepository aiLogRepository,
            TechnicianRecommendationService recommendationService,
            TechnicianRepository technicianRepository) {
        this.repository = repository;
        this.technicianService = technicianService;
        this.aiIntegrationService = aiIntegrationService;
        this.aiLogRepository = aiLogRepository;
        this.recommendationService = recommendationService;
        this.technicianRepository = technicianRepository;
    }

    @Transactional
    public ServiceRequest createRequest(ServiceRequestInputDto dto, User currentUser) {
        if (currentUser.getRole() == Role.TECHNICIAN) {
            throw new ForbiddenException("Technicians cannot create new service requests.");
        }

        String normalizedLocationType = aiIntegrationService.normalizeLocationType(dto.getLocationType());
        int peopleAffected = dto.getPeopleAffected() != null ? Math.max(0, dto.getPeopleAffected()) : 1;
        boolean safetyConcern = Boolean.TRUE.equals(dto.getSafetyConcern());
        boolean essentialInterrupted = Boolean.TRUE.equals(dto.getEssentialServiceInterrupted());
        boolean recurringIssue = Boolean.TRUE.equals(dto.getRecurringIssue());

        // Invoke AI microservice without blocking creation if Flask is unavailable.
        AiAnalyzeRequestDto aiInput = new AiAnalyzeRequestDto();
        aiInput.setDescription(dto.getDescription().trim());
        aiInput.setCategory(dto.getCategory());
        aiInput.setLocationType(normalizedLocationType);
        aiInput.setPeopleAffected(peopleAffected);
        aiInput.setSafetyConcern(safetyConcern);
        aiInput.setEssentialServiceInterrupted(essentialInterrupted);
        aiInput.setRecurringIssue(recurringIssue);
        AiAnalysisResponseDto aiResult = aiIntegrationService.analyzeComplaint(aiInput);

        ServiceRequest request = new ServiceRequest();
        request.setTitle(dto.getTitle().trim());
        request.setDescription(dto.getDescription().trim());
        request.setLocation(dto.getLocation().trim());
        request.setLocationType(normalizedLocationType);
        request.setPeopleAffected(peopleAffected);
        request.setSafetyConcern(safetyConcern);
        request.setEssentialServiceInterrupted(essentialInterrupted);
        request.setRecurringIssue(recurringIssue);
        request.setStatus(DEFAULT_STATUS);
        request.setCreatedBy(currentUser);

        // Persist immutable AI analysis audit fields
        request.setAiAvailable(aiResult.aiAvailable());
        request.setPredictedCategory(aiResult.predictedCategory());
        request.setCategoryConfidence(aiResult.categoryConfidence());
        request.setCategoryModelName(aiResult.categoryModelName());
        request.setCategorySource(aiResult.categorySource());
        request.setSuggestedPriority(aiResult.suggestedPriority());
        request.setPriorityConfidence(aiResult.priorityConfidence());
        request.setPriorityModelName(aiResult.priorityModelName());
        request.setPrioritySource(aiResult.prioritySource());
        request.setAiReason(truncate(aiResult.reason(), 2000));
        request.setAiEmergencyGuidance(truncate(aiResult.emergencyGuidance(), 1000));
        request.setAiSafetyEscalated(aiResult.safetyEscalated());
        request.setAiRequiresAdminReview(aiResult.requiresAdminReview());
        request.setAiErrorMessage(
                aiResult.aiAvailable() ? null : truncate(aiResult.statusMessage(), 500)
        );

        // Final initial category (never silently losing user input)
        String initialCategory = (dto.getCategory() != null && !dto.getCategory().isBlank())
                ? dto.getCategory().trim()
                : (aiResult.predictedCategory() != null ? aiResult.predictedCategory() : "Other");
        request.setCategory(initialCategory);

        // Final initial priority (safety escalation always floors priority safely)
        String requestedPriority = (dto.getPriority() != null && !dto.getPriority().isBlank())
                ? normalizeOrDefault(dto.getPriority(), DEFAULT_PRIORITY)
                : (aiResult.suggestedPriority() != null ? aiResult.suggestedPriority() : DEFAULT_PRIORITY);

        if (aiResult.safetyEscalated() && aiResult.suggestedPriority() != null) {
            int reqRank = PRIORITY_RANK.getOrDefault(requestedPriority, 1);
            int safeRank = PRIORITY_RANK.getOrDefault(aiResult.suggestedPriority(), 2);
            if (safeRank > reqRank) {
                requestedPriority = aiResult.suggestedPriority();
            }
        }
        request.setPriority(requestedPriority);

        boolean emergencyFlag = "CRITICAL".equalsIgnoreCase(requestedPriority) || aiResult.safetyEscalated();
        request.setEmergencyAttentionRequired(emergencyFlag);
        if (emergencyFlag) {
            request.setAiRequiresAdminReview(true);
        }

        Technician assignedTechnician = null;
        if (currentUser.getRole() == Role.ADMIN && dto.getTechnicianId() != null) {
            assignedTechnician = technicianService.getTechnicianById(dto.getTechnicianId());
            request.setTechnician(assignedTechnician);
            request.setAssignedAt(LocalDateTime.now());
            request.setAutoAssigned(false);
            request.setNeedsManualAssignment(false);
            request.setAssignmentReason(truncate(
                    emergencyFlag
                            ? "Manually assigned by administrator. EMERGENCY: Immediate admin & safety response required."
                            : "Manually assigned by administrator during request creation.",
                    1000
            ));
        } else {
            assignedTechnician = attemptAutoAssignment(request, emergencyFlag);
        }

        ServiceRequest savedRequest = repository.saveAndFlush(request);

        AiClassificationLog logEntry = new AiClassificationLog();
        logEntry.setRequest(savedRequest);
        logEntry.setPredictedCategory(aiResult.predictedCategory());
        logEntry.setCategoryConfidence(aiResult.categoryConfidence());
        logEntry.setCategoryFallbackUsed(aiResult.categoryFallbackUsed());
        logEntry.setSuggestedPriority(aiResult.suggestedPriority());
        logEntry.setPriorityConfidence(aiResult.priorityConfidence());
        logEntry.setSafetyEscalated(aiResult.safetyEscalated());
        logEntry.setAiAvailable(aiResult.aiAvailable());
        logEntry.setRequiresAdminReview(aiResult.requiresAdminReview());
        aiLogRepository.save(logEntry);

        if (assignedTechnician != null) {
            technicianService.updateTechnicianAvailability(assignedTechnician);
        }

        return savedRequest;
    }

    @Transactional
    public ServiceRequest reviewAiSuggestion(Long id, AiReviewRequestDto dto, User adminUser) {
        if (adminUser.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only administrators can review or override AI suggestions.");
        }

        ServiceRequest request = findByIdOrThrow(id);
        String confirmedCategory = dto.getConfirmedCategory().trim();
        String confirmedPriority = normalizeOrDefault(dto.getConfirmedPriority(), DEFAULT_PRIORITY);

        boolean categoryChanged = request.getPredictedCategory() != null
                && !request.getPredictedCategory().equalsIgnoreCase(confirmedCategory);
        boolean priorityChanged = request.getSuggestedPriority() != null
                && !request.getSuggestedPriority().equalsIgnoreCase(confirmedPriority);

        request.setCategory(confirmedCategory);
        request.setPriority(confirmedPriority);
        request.setAiOverridden(categoryChanged || priorityChanged);
        request.setAiRequiresAdminReview(false);
        request.setAiReviewedBy(adminUser);
        request.setAiReviewedAt(LocalDateTime.now());

        return repository.saveAndFlush(request);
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
        return assignTechnician(requestId, technicianId, null);
    }

    @Transactional
    public ServiceRequest assignTechnician(
            Long requestId, Long technicianId, AssignTechnicianRequestDto options) {
        ServiceRequest request = findByIdOrThrow(requestId);
        String currentStatus = normalizeOrDefault(request.getStatus(), DEFAULT_STATUS);

        if ("COMPLETED".equals(currentStatus) || STATUS_CANCELLED.equals(currentStatus)) {
            throw new ConflictException(
                    "Cannot assign a technician to a " + currentStatus + " request."
            );
        }

        Technician oldTechnician = request.getTechnician();
        if (oldTechnician != null && oldTechnician.getId().equals(technicianId)) {
            throw new ConflictException("This technician is already assigned to this request.");
        }

        Technician newTechnician = technicianService.getTechnicianById(technicianId);
        boolean isAvailable = "AVAILABLE".equalsIgnoreCase(newTechnician.getAvailability());

        boolean override = options != null && Boolean.TRUE.equals(options.getOverrideUnavailable());
        String overrideReason = options != null && options.getOverrideReason() != null
                ? options.getOverrideReason().trim()
                : "";

        if (!isAvailable) {
            if (!override || overrideReason.isEmpty()) {
                throw new ConflictException(
                        "Technician is currently " + newTechnician.getAvailability()
                                + ". Provide an explicit override and reason to assign."
                );
            }
            request.setAssignmentOverrideReason(overrideReason);
            request.setAssignmentReason(truncate(
                    "Manually assigned by administrator (override: " + overrideReason + ").",
                    1000
            ));
        } else {
            request.setAssignmentOverrideReason(null);
            request.setAssignmentReason(truncate(
                    oldTechnician != null
                            ? "Manually reassigned by administrator."
                            : "Manually assigned by administrator.",
                    1000
            ));
        }

        request.setTechnician(newTechnician);
        request.setAssignedAt(LocalDateTime.now());
        request.setAutoAssigned(false);
        request.setAssignmentScore(null);
        request.setNeedsManualAssignment(false);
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
        String currentStatus = normalizeOrDefault(request.getStatus(), DEFAULT_STATUS);
        boolean activeRequest = !"COMPLETED".equals(currentStatus) && !STATUS_CANCELLED.equals(currentStatus);

        request.setTechnician(null);
        request.setAssignmentOverrideReason(null);
        request.setAssignedAt(null);
        request.setAutoAssigned(false);
        request.setAssignmentScore(null);
        request.setNeedsManualAssignment(activeRequest);
        request.setAssignmentReason(activeRequest
                ? "Unassigned by administrator. Manual assignment required."
                : null);
        ServiceRequest savedRequest = repository.saveAndFlush(request);

        if (oldTechnician != null) {
            technicianService.updateTechnicianAvailability(oldTechnician);
        }

        return savedRequest;
    }

    /**
     * Automatically selects and assigns the highest-scoring eligible exact-match
     * technician using pessimistic row locking to prevent race conditions.
     */
    private Technician attemptAutoAssignment(ServiceRequest request, boolean emergencyFlag) {
        if (request.getTechnician() != null) {
            return request.getTechnician();
        }

        TechnicianRecommendationResponseDto rec =
                recommendationService.recommendExactForAutoAssignment(request);

        if (rec != null && rec.recommendations() != null) {
            for (TechnicianRecommendationItemDto candidate : rec.recommendations()) {
                Technician locked = technicianRepository
                        .findByIdForUpdate(candidate.technicianId())
                        .orElse(null);
                if (locked == null) {
                    continue;
                }
                boolean accountActive = locked.getUser() == null || locked.getUser().isEnabled();
                boolean stillAvailable = "AVAILABLE".equalsIgnoreCase(locked.getAvailability());
                if (!accountActive || !stillAvailable) {
                    continue;
                }

                String reason = candidate.reason();
                if (emergencyFlag) {
                    reason = "EMERGENCY FLAGGED: Immediate admin & safety response required (technician assignment is not a substitute for emergency procedures). "
                            + reason;
                }

                request.setTechnician(locked);
                request.setAssignedAt(LocalDateTime.now());
                request.setAutoAssigned(true);
                request.setAssignmentScore(candidate.score());
                request.setAssignmentReason(truncate(reason, 1000));
                request.setNeedsManualAssignment(false);
                return locked;
            }
        }

        String category = request.getCategory() != null ? request.getCategory() : "this category";
        String unassignedReason = emergencyFlag
                ? "EMERGENCY FLAGGED: Immediate admin & safety response required. No available "
                        + category + " technician was found — manual assignment required."
                : "No eligible available " + category
                        + " technician found at submission time. Manual assignment required.";
        request.setTechnician(null);
        request.setAssignedAt(null);
        request.setAutoAssigned(false);
        request.setAssignmentScore(null);
        request.setNeedsManualAssignment(true);
        request.setAssignmentReason(truncate(unassignedReason, 1000));
        return null;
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
        if (dto.getLocationType() != null && !dto.getLocationType().isBlank()) {
            existingRequest.setLocationType(aiIntegrationService.normalizeLocationType(dto.getLocationType()));
        }
        existingRequest.setPriority(normalizeOrDefault(
                dto.getPriority(),
                existingRequest.getPriority() != null ? existingRequest.getPriority() : DEFAULT_PRIORITY
        ));
        String nextStatus = normalizeOrDefault(
                dto.getStatus(),
                existingRequest.getStatus() != null ? existingRequest.getStatus() : DEFAULT_STATUS
        );
        existingRequest.setStatus(nextStatus);
        updateResolvedAt(existingRequest, nextStatus);

        if (dto.getMaintenanceNotes() != null) {
            existingRequest.setMaintenanceNotes(dto.getMaintenanceNotes().trim());
        }

        if (Boolean.TRUE.equals(dto.getUnassignTechnician())) {
            existingRequest.setTechnician(null);
            existingRequest.setAssignedAt(null);
            existingRequest.setAutoAssigned(false);
            existingRequest.setAssignmentScore(null);
            existingRequest.setNeedsManualAssignment(
                    !"COMPLETED".equals(nextStatus) && !STATUS_CANCELLED.equals(nextStatus)
            );
            existingRequest.setAssignmentReason("Unassigned by administrator.");
        } else if (dto.getTechnicianId() != null) {
            Technician newTechnician = technicianService.getTechnicianById(dto.getTechnicianId());
            if (oldTechnician == null || !oldTechnician.getId().equals(newTechnician.getId())) {
                existingRequest.setTechnician(newTechnician);
                existingRequest.setAssignedAt(LocalDateTime.now());
                existingRequest.setAutoAssigned(false);
                existingRequest.setAssignmentScore(null);
                existingRequest.setNeedsManualAssignment(false);
                existingRequest.setAssignmentReason("Manually assigned by administrator.");
            }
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
        if (dto.getLocationType() != null && !dto.getLocationType().isBlank()) {
            existingRequest.setLocationType(aiIntegrationService.normalizeLocationType(dto.getLocationType()));
        }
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
        updateResolvedAt(existingRequest, targetStatus);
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

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    private void updateResolvedAt(ServiceRequest request, String nextStatus) {
        if ("COMPLETED".equals(nextStatus)) {
            if (request.getResolvedAt() == null) {
                request.setResolvedAt(LocalDateTime.now());
            }
        } else {
            request.setResolvedAt(null);
        }
    }
}

