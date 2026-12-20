
package com.maintenance.servicemanagement.controller;

import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.service.TechnicianService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/technicians")
@CrossOrigin(origins = "http://localhost:5173")
public class TechnicianController {

    private final TechnicianService technicianService;

    public TechnicianController(TechnicianService technicianService) {
        this.technicianService = technicianService;
    }

    // Get all technicians
    @GetMapping
    public ResponseEntity<List<Technician>> getAllTechnicians() {
        return ResponseEntity.ok(
                technicianService.getAllTechnicians()
        );
    }

    // Get technician by ID
    @GetMapping("/{id}")
    public ResponseEntity<Technician> getTechnicianById(
            @PathVariable Long id) {

        return technicianService.getTechnicianById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Add technician
    @PostMapping
    public ResponseEntity<?> addTechnician(
            @RequestBody Technician technician) {

        try {
            Technician savedTechnician =
                    technicianService.addTechnician(technician);

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(savedTechnician);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(e.getMessage());
        }
    }

    // Update technician
    @PutMapping("/{id}")
    public ResponseEntity<?> updateTechnician(
            @PathVariable Long id,
            @RequestBody Technician technician) {

        try {
            Technician updatedTechnician =
                    technicianService.updateTechnician(id, technician);

            return ResponseEntity.ok(updatedTechnician);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(e.getMessage());

        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    // Delete technician
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteTechnician(
            @PathVariable Long id) {

        try {
            technicianService.deleteTechnician(id);

            return ResponseEntity.ok(
                    "Technician deleted successfully!"
            );

        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
