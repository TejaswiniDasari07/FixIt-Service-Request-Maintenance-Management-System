package com.maintenance.servicemanagement.controller;

import com.maintenance.servicemanagement.dto.AiAnalysisResponseDto;
import com.maintenance.servicemanagement.dto.AiAnalyzeRequestDto;
import com.maintenance.servicemanagement.entity.AiClassificationLog;
import com.maintenance.servicemanagement.repository.AiClassificationLogRepository;
import com.maintenance.servicemanagement.service.AiIntegrationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiIntegrationService aiIntegrationService;
    private final AiClassificationLogRepository logRepository;

    public AiController(
            AiIntegrationService aiIntegrationService,
            AiClassificationLogRepository logRepository) {
        this.aiIntegrationService = aiIntegrationService;
        this.logRepository = logRepository;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(aiIntegrationService.checkHealth());
    }

    @PostMapping("/analyze")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<AiAnalysisResponseDto> analyze(
            @Valid @RequestBody AiAnalyzeRequestDto request) {
        AiAnalysisResponseDto response = aiIntegrationService.analyzeComplaint(request);
        AiClassificationLog entry = new AiClassificationLog();
        entry.setPredictedCategory(response.predictedCategory());
        entry.setCategoryConfidence(response.categoryConfidence());
        entry.setCategoryFallbackUsed(response.categoryFallbackUsed());
        entry.setSuggestedPriority(response.suggestedPriority());
        entry.setPriorityConfidence(response.priorityConfidence());
        entry.setSafetyEscalated(response.safetyEscalated());
        entry.setAiAvailable(response.aiAvailable());
        entry.setRequiresAdminReview(response.requiresAdminReview());
        logRepository.save(entry);
        return ResponseEntity.ok(response);
    }
}
