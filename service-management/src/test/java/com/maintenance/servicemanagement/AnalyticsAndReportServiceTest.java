package com.maintenance.servicemanagement;

import com.maintenance.servicemanagement.entity.AiClassificationLog;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.exception.BadRequestException;
import com.maintenance.servicemanagement.repository.AiClassificationLogRepository;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import com.maintenance.servicemanagement.service.AnalyticsService;
import com.maintenance.servicemanagement.service.ReportExportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsAndReportServiceTest {

    @Mock
    private ServiceRequestRepository requestRepository;
    @Mock
    private TechnicianRepository technicianRepository;
    @Mock
    private AiClassificationLogRepository aiLogRepository;

    private AnalyticsService analyticsService;
    private ReportExportService reportExportService;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsService(requestRepository, technicianRepository, aiLogRepository);
        reportExportService = new ReportExportService(analyticsService);
    }

    @Test
    void rejectsInvertedDateRange() {
        assertThrows(
                BadRequestException.class,
                () -> analyticsService.resolveDateRange(LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1))
        );
    }

    @Test
    void computesRealOverviewAndResolutionHoursAndNeutralizesCsvFormula() throws Exception {
        Technician tech = new Technician();
        tech.setId(1L);
        tech.setName("Rahul");
        tech.setSpecialization("Electrical");
        tech.setAvailability("AVAILABLE");

        ServiceRequest r1 = new ServiceRequest();
        r1.setId(1L);
        r1.setTitle("=CMD|' /C calc'!A0");
        r1.setDescription("Fan stopped");
        r1.setCategory("Electrical");
        r1.setPriority("HIGH");
        r1.setStatus("COMPLETED");
        r1.setTechnician(tech);
        r1.setCreatedAt(LocalDateTime.of(2026, 12, 10, 10, 0));
        r1.setResolvedAt(LocalDateTime.of(2026, 12, 10, 14, 0));

        when(requestRepository.findWithinRange(any(), any())).thenReturn(List.of(r1));
        when(technicianRepository.findAll()).thenReturn(List.of(tech));
        when(aiLogRepository.findWithinRange(any(), any())).thenReturn(List.of(new AiClassificationLog()));

        Map<String, Object> ov = analyticsService.getOverview(null, null);
        assertEquals(1L, ov.get("totalRequests"));
        assertEquals(1L, ov.get("completedRequests"));
        assertEquals(1L, ov.get("highPriorityRequests"));

        List<Map<String, Object>> techPerf = analyticsService.getTechnicianPerformance(null, null);
        assertEquals(4.0, techPerf.get(0).get("averageResolutionHours"));

        Map<String, Object> aiPerf = analyticsService.getAiPerformance(null, null);
        assertEquals(1L, aiPerf.get("totalClassifications"));

        String csv = new String(reportExportService.exportCsv(null, null), StandardCharsets.UTF_8);
        assertTrue(csv.contains("'=CMD|"), "CSV formula injection must be neutralized");

        byte[] xlsx = reportExportService.exportExcel(null, null);
        assertEquals('P', (char) xlsx[0]);
        assertEquals('K', (char) xlsx[1]);

        byte[] pdf = reportExportService.exportPdf(null, null);
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
    }

    @Test
    void handlesEmptyDatabaseCleanly() {
        when(requestRepository.findWithinRange(any(), any())).thenReturn(List.of());
        when(technicianRepository.findAll()).thenReturn(List.of());

        Map<String, Object> ov = analyticsService.getOverview(null, null);
        assertEquals(0L, ov.get("totalRequests"));
        assertEquals(0L, ov.get("totalTechnicians"));
    }
}
