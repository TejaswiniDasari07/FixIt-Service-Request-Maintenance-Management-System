package com.maintenance.servicemanagement.controller;

import com.maintenance.servicemanagement.dto.TechnicianInputDto;
import com.maintenance.servicemanagement.dto.TechnicianLoginDto;
import com.maintenance.servicemanagement.dto.TechnicianRecommendRequestDto;
import com.maintenance.servicemanagement.dto.TechnicianRecommendationResponseDto;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.service.TechnicianRecommendationService;
import com.maintenance.servicemanagement.service.TechnicianService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/technicians")
public class TechnicianController {

    private final TechnicianService technicianService;
    private final TechnicianRecommendationService recommendationService;

    public TechnicianController(
            TechnicianService technicianService,
            TechnicianRecommendationService recommendationService) {
        this.technicianService = technicianService;
        this.recommendationService = recommendationService;
    }

    @PostMapping("/recommend")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TechnicianRecommendationResponseDto> recommendTechnicians(
            @Valid @RequestBody TechnicianRecommendRequestDto request) {
        return ResponseEntity.ok(
                recommendationService.recommendForRequest(request.getRequestId())
        );
    }

    @GetMapping
    public ResponseEntity<List<Technician>> getAllTechnicians() {
        return ResponseEntity.ok(technicianService.getAllTechnicians());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Technician> getTechnicianById(@PathVariable Long id) {
        return ResponseEntity.ok(technicianService.getTechnicianById(id));
    }

    @PostMapping
    public ResponseEntity<Technician> addTechnician(
            @Valid @RequestBody TechnicianInputDto technician) {
        Technician savedTechnician = technicianService.addTechnician(technician);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedTechnician);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Technician> updateTechnician(
            @PathVariable Long id,
            @Valid @RequestBody TechnicianInputDto technician) {
        Technician updatedTechnician = technicianService.updateTechnician(id, technician);
        return ResponseEntity.ok(updatedTechnician);
    }

    @PostMapping("/{id}/login")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Technician> createTechnicianLogin(
            @PathVariable Long id,
            @Valid @RequestBody TechnicianLoginDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(technicianService.createLoginForTechnician(id, dto.getPassword()));
    }

    @PutMapping("/{id}/availability")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Technician> updateAvailability(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(
                technicianService.updateAvailability(id, body.get("availability"))
        );
    }

    @PutMapping("/{id}/account-status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Technician> updateAccountStatus(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        return ResponseEntity.ok(technicianService.setAccountEnabled(id, enabled));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteTechnician(@PathVariable Long id) {
        technicianService.deleteTechnician(id);
        return ResponseEntity.ok("Technician deleted successfully!");
    }
}
