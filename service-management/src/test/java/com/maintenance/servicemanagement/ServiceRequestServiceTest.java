package com.maintenance.servicemanagement;

import com.maintenance.servicemanagement.dto.AiAnalysisResponseDto;
import com.maintenance.servicemanagement.dto.AiReviewRequestDto;
import com.maintenance.servicemanagement.dto.AssignTechnicianRequestDto;
import com.maintenance.servicemanagement.dto.ServiceRequestInputDto;
import com.maintenance.servicemanagement.dto.TechnicianRecommendationItemDto;
import com.maintenance.servicemanagement.dto.TechnicianRecommendationResponseDto;
import com.maintenance.servicemanagement.entity.*;
import com.maintenance.servicemanagement.exception.ConflictException;
import com.maintenance.servicemanagement.exception.ForbiddenException;
import com.maintenance.servicemanagement.repository.AiClassificationLogRepository;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import com.maintenance.servicemanagement.service.AiIntegrationService;
import com.maintenance.servicemanagement.service.ServiceRequestService;
import com.maintenance.servicemanagement.service.TechnicianRecommendationService;
import com.maintenance.servicemanagement.service.TechnicianService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceRequestServiceTest {

    @Mock
    private ServiceRequestRepository requestRepository;
    @Mock
    private TechnicianService technicianService;
    @Mock
    private AiIntegrationService aiIntegrationService;
    @Mock
    private AiClassificationLogRepository aiLogRepository;
    @Mock
    private TechnicianRecommendationService recommendationService;
    @Mock
    private TechnicianRepository technicianRepository;

    private ServiceRequestService service;

    @BeforeEach
    void setUp() {
        service = new ServiceRequestService(
                requestRepository,
                technicianService,
                aiIntegrationService,
                aiLogRepository,
                recommendationService,
                technicianRepository
        );
    }

    private User user(long id, Role role) {
        User u = new User();
        u.setId(id);
        u.setFullName(role.name() + " " + id);
        u.setEmail(role.name().toLowerCase() + id + "@test.local");
        u.setRole(role);
        u.setEnabled(true);
        return u;
    }

    @Test
    void safetyEscalationOverridesLowUserPriority() {
        User regularUser = user(1L, Role.USER);
        ServiceRequestInputDto dto = new ServiceRequestInputDto();
        dto.setTitle("Sparking panel");
        dto.setDescription("Electrical switch board is sparking");
        dto.setLocation("Room 101");
        dto.setPriority("LOW");

        when(aiIntegrationService.normalizeLocationType(any())).thenReturn("Classroom");
        when(aiIntegrationService.analyzeComplaint(any())).thenReturn(new AiAnalysisResponseDto(
                true, "Electrical", 0.9, "Calibrated Linear SVM", "ML", false, null,
                "CRITICAL", null, "Safety Rule Override", "SAFETY_RULE",
                "Safety escalation triggered", "Evacuate/isolate", true, List.of(), List.of(), true, "Escalated"
        ));
        when(requestRepository.saveAndFlush(any(ServiceRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        ServiceRequest saved = service.createRequest(dto, regularUser);
        assertEquals("CRITICAL", saved.getPriority());
        assertTrue(saved.isAiSafetyEscalated());
        assertTrue(saved.isEmergencyAttentionRequired());
        assertTrue(saved.isAiRequiresAdminReview());
        assertTrue(saved.isNeedsManualAssignment());
        assertNull(saved.getTechnician());
        verify(aiLogRepository, times(1)).save(any(AiClassificationLog.class));
    }

    @Test
    void autoAssignsHighestScoringEligibleTechnicianOnCreate() {
        User regularUser = user(1L, Role.USER);
        ServiceRequestInputDto dto = new ServiceRequestInputDto();
        dto.setTitle("AC not cooling");
        dto.setDescription("Air conditioner blowing warm air");
        dto.setLocation("Room 202");

        Technician acTech = new Technician();
        acTech.setId(8L);
        acTech.setName("Deepak Patel");
        acTech.setRoleTitle("AC Technician");
        acTech.setSpecialization("HVAC");
        acTech.setAvailability("AVAILABLE");

        when(aiIntegrationService.normalizeLocationType(any())).thenReturn("Classroom");
        when(aiIntegrationService.analyzeComplaint(any())).thenReturn(new AiAnalysisResponseDto(
                true, "HVAC", 0.92, "Calibrated Linear SVM", "ML", false, null,
                "MEDIUM", 0.85, "Gradient Boosting", "ML",
                "Normal cooling issue", null, false, List.of(), List.of(), false, "OK"
        ));
        when(recommendationService.recommendExactForAutoAssignment(any(ServiceRequest.class)))
                .thenReturn(new TechnicianRecommendationResponseDto(
                        null, "HVAC", "RULE_BASED_WEIGHTED_SCORING", java.util.Map.of(),
                        "Found 1", List.of(new TechnicianRecommendationItemDto(
                                8L, "Deepak Patel", "HVAC", "AVAILABLE",
                                0, 0, 0, 50, 25, 25, 100.0,
                                "Exact specialization match (AC Technician); currently AVAILABLE."
                        )), 0, 0
                ));
        when(technicianRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(acTech));
        when(requestRepository.saveAndFlush(any(ServiceRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        ServiceRequest saved = service.createRequest(dto, regularUser);
        assertEquals(8L, saved.getTechnician().getId());
        assertTrue(saved.isAutoAssigned());
        assertFalse(saved.isNeedsManualAssignment());
        assertNotNull(saved.getAssignedAt());
        assertEquals(100.0, saved.getAssignmentScore());
        verify(technicianService, times(1)).updateTechnicianAvailability(acTech);
    }

    @Test
    void userCannotAccessAnotherUsersRequest() {
        User owner = user(1L, Role.USER);
        User other = user(2L, Role.USER);
        ServiceRequest req = new ServiceRequest();
        req.setId(50L);
        req.setCreatedBy(owner);

        when(requestRepository.findById(50L)).thenReturn(Optional.of(req));

        assertThrows(ForbiddenException.class, () -> service.getRequestById(50L, other));
    }

    @Test
    void technicianCannotAccessAnotherTechniciansRequest() {
        User techUser1 = user(10L, Role.TECHNICIAN);
        User techUser2 = user(20L, Role.TECHNICIAN);
        Technician assigned = new Technician();
        assigned.setId(1L);
        assigned.setUser(techUser1);

        ServiceRequest req = new ServiceRequest();
        req.setId(51L);
        req.setTechnician(assigned);

        when(requestRepository.findById(51L)).thenReturn(Optional.of(req));

        assertThrows(ForbiddenException.class, () -> service.getRequestById(51L, techUser2));
    }

    @Test
    void duplicateAndBusyWithoutOverrideAssignmentsThrowConflict() {
        Technician busyTech = new Technician();
        busyTech.setId(5L);
        busyTech.setAvailability("BUSY");

        ServiceRequest req = new ServiceRequest();
        req.setId(99L);
        req.setStatus("PENDING");
        req.setTechnician(busyTech);

        when(requestRepository.findById(99L)).thenReturn(Optional.of(req));

        assertThrows(ConflictException.class, () -> service.assignTechnician(99L, 5L, null));

        req.setTechnician(null);
        when(technicianService.getTechnicianById(5L)).thenReturn(busyTech);

        assertThrows(ConflictException.class, () -> service.assignTechnician(99L, 5L, null));

        AssignTechnicianRequestDto override = new AssignTechnicianRequestDto();
        override.setOverrideUnavailable(true);
        override.setOverrideReason("Urgent backup");
        when(requestRepository.saveAndFlush(any(ServiceRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        ServiceRequest saved = service.assignTechnician(99L, 5L, override);
        assertEquals("Urgent backup", saved.getAssignmentOverrideReason());
    }

    @Test
    void adminReviewRecordsOverrideAndPreservesOriginalPrediction() {
        User admin = user(1L, Role.ADMIN);
        ServiceRequest req = new ServiceRequest();
        req.setId(77L);
        req.setPredictedCategory("Plumbing");
        req.setSuggestedPriority("MEDIUM");
        req.setCategory("Plumbing");
        req.setPriority("MEDIUM");

        when(requestRepository.findById(77L)).thenReturn(Optional.of(req));
        when(requestRepository.saveAndFlush(any(ServiceRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        AiReviewRequestDto review = new AiReviewRequestDto();
        review.setConfirmedCategory("Civil");
        review.setConfirmedPriority("HIGH");

        ServiceRequest result = service.reviewAiSuggestion(77L, review, admin);
        assertEquals("Plumbing", result.getPredictedCategory());
        assertEquals("MEDIUM", result.getSuggestedPriority());
        assertEquals("Civil", result.getCategory());
        assertEquals("HIGH", result.getPriority());
        assertTrue(result.isAiOverridden());
        assertNotNull(result.getAiReviewedAt());
    }
}
