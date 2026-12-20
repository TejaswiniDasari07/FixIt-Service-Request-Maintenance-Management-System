package com.maintenance.servicemanagement.controller;

import com.maintenance.servicemanagement.dto.AiAnalysisResponseDto;
import com.maintenance.servicemanagement.dto.AiAnalyzeRequestDto;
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

    public AiController(AiIntegrationService aiIntegrationService) {
        this.aiIntegrationService = aiIntegrationService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(aiIntegrationService.checkHealth());
    }

    @PostMapping("/analyze")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<AiAnalysisResponseDto> analyze(
            @Valid @RequestBody AiAnalyzeRequestDto request) {
        return ResponseEntity.ok(aiIntegrationService.analyzeComplaint(request));
    }
}
