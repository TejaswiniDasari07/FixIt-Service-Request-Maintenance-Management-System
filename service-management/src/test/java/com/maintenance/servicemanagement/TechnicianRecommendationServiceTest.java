package com.maintenance.servicemanagement;

import com.maintenance.servicemanagement.dto.TechnicianRecommendationResponseDto;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import com.maintenance.servicemanagement.service.TechnicianRecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TechnicianRecommendationServiceTest {

    @Mock
    private ServiceRequestRepository requestRepository;

    @Mock
    private TechnicianRepository technicianRepository;

    private TechnicianRecommendationService service;

    @BeforeEach
    void setUp() {
        service = new TechnicianRecommendationService(
                requestRepository, technicianRepository, 50, 25, 25, 5
        );
    }

    private Technician tech(long id, String name, String spec, String avail) {
        Technician t = new Technician();
        t.setId(id);
        t.setName(name);
        t.setSpecialization(spec);
        t.setAvailability(avail);
        return t;
    }

    @Test
    void recommendsExactMatchBeforeGeneralMaintenanceAndExcludesBusyAndNonMatching() {
        ServiceRequest req = new ServiceRequest();
        req.setId(10L);
        req.setCategory("HVAC");

        Technician hvacAvail = tech(1L, "Alice HVAC", "Air Conditioning", "AVAILABLE");
        Technician hvacBusy = tech(2L, "Bob HVAC", "HVAC", "BUSY");
        Technician genAvail = tech(3L, "Carol Gen", "General Maintenance", "AVAILABLE");
        Technician plumber = tech(4L, "Dave Plumb", "Plumbing", "AVAILABLE");

        when(requestRepository.findById(10L)).thenReturn(Optional.of(req));
        when(technicianRepository.findAll()).thenReturn(List.of(hvacAvail, hvacBusy, genAvail, plumber));
        when(requestRepository.countByTechnicianIdAndStatusNotIn(eq(1L), anyCollection())).thenReturn(0L);
        when(requestRepository.countByTechnicianIdAndStatusNotIn(eq(2L), anyCollection())).thenReturn(2L);
        when(requestRepository.countByTechnicianIdAndStatusNotIn(eq(3L), anyCollection())).thenReturn(0L);
        when(requestRepository.countByTechnicianIdAndStatusIgnoreCase(eq(1L), eq("PENDING"))).thenReturn(0L);
        when(requestRepository.countByTechnicianIdAndStatusIgnoreCase(eq(1L), eq("COMPLETED"))).thenReturn(4L);
        when(requestRepository.countByTechnicianIdAndStatusIgnoreCase(eq(3L), eq("PENDING"))).thenReturn(0L);
        when(requestRepository.countByTechnicianIdAndStatusIgnoreCase(eq(3L), eq("COMPLETED"))).thenReturn(1L);

        TechnicianRecommendationResponseDto resp = service.recommendForRequest(10L);

        assertEquals("RULE_BASED_WEIGHTED_SCORING", resp.algorithm());
        assertEquals(2, resp.recommendations().size());
        assertEquals(1, resp.unavailableMatchingCount());
        assertEquals(1, resp.nonMatchingCount());
        assertEquals("Alice HVAC", resp.recommendations().get(0).technicianName());
        assertEquals(100.0, resp.recommendations().get(0).score());
        assertTrue(resp.recommendations().get(0).reason().contains("4 completed historical"));
        assertEquals("Carol Gen", resp.recommendations().get(1).technicianName());
        assertEquals(75.0, resp.recommendations().get(1).score());
        assertTrue(resp.recommendations().get(1).reason().contains("insufficient completion history"));
    }

    @Test
    void returnsEmptyRecommendationsAndMessageWhenOnlyBusyMatchExists() {
        ServiceRequest req = new ServiceRequest();
        req.setId(20L);
        req.setCategory("Electrical");

        Technician elecBusy = tech(1L, "Eve Elec", "Electrical", "BUSY");
        when(requestRepository.findById(20L)).thenReturn(Optional.of(req));
        when(technicianRepository.findAll()).thenReturn(List.of(elecBusy));
        when(requestRepository.countByTechnicianIdAndStatusNotIn(eq(1L), anyCollection())).thenReturn(1L);

        TechnicianRecommendationResponseDto resp = service.recommendForRequest(20L);

        assertTrue(resp.recommendations().isEmpty());
        assertEquals(1, resp.unavailableMatchingCount());
        assertTrue(resp.message().contains("No available Electrical technicians"));
    }

    @Test
    void recommendsSecurityAndExcludesUnavailableAndGeneralMaintenance() {
        ServiceRequest req = new ServiceRequest();
        req.setId(30L);
        req.setCategory("Security and Safety");

        Technician cctv = tech(1L, "Arjun CCTV", "Security and Safety", "AVAILABLE");
        Technician accessUnavail = tech(2L, "Neha Access", "Security and Safety", "UNAVAILABLE");
        Technician gen = tech(3L, "Mahesh Gen", "General Maintenance", "AVAILABLE");

        when(requestRepository.findById(30L)).thenReturn(Optional.of(req));
        when(technicianRepository.findAll()).thenReturn(List.of(cctv, accessUnavail, gen));
        when(requestRepository.countByTechnicianIdAndStatusNotIn(eq(1L), anyCollection())).thenReturn(0L);
        when(requestRepository.countByTechnicianIdAndStatusNotIn(eq(2L), anyCollection())).thenReturn(0L);
        when(requestRepository.countByTechnicianIdAndStatusIgnoreCase(eq(1L), eq("PENDING"))).thenReturn(0L);
        when(requestRepository.countByTechnicianIdAndStatusIgnoreCase(eq(1L), eq("COMPLETED"))).thenReturn(0L);

        TechnicianRecommendationResponseDto resp = service.recommendForRequest(30L);

        assertEquals(1, resp.recommendations().size());
        assertEquals("Arjun CCTV", resp.recommendations().get(0).technicianName());
        assertEquals(1, resp.unavailableMatchingCount());
        assertEquals(1, resp.nonMatchingCount());
    }
}
