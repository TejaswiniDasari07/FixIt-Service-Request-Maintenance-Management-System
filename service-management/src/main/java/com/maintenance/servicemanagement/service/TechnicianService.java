
package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.entity.ServiceRequest;

import com.maintenance.servicemanagement.repository.TechnicianRepository;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class TechnicianService {

    private final TechnicianRepository technicianRepository;
    private final ServiceRequestRepository serviceRequestRepository;

    public TechnicianService(
            TechnicianRepository technicianRepository,
            ServiceRequestRepository serviceRequestRepository) {

        this.technicianRepository = technicianRepository;
        this.serviceRequestRepository = serviceRequestRepository;
    }

    // Get all technicians
    public List<Technician> getAllTechnicians() {
        return technicianRepository.findAll();
    }

    // Get technician by ID
    public Optional<Technician> getTechnicianById(Long id) {
        return technicianRepository.findById(id);
    }

    // Add technician
    public Technician addTechnician(Technician technician) {

        if (technicianRepository.existsByEmail(technician.getEmail())) {
            throw new IllegalArgumentException("Email already exists!");
        }

        if (technician.getAvailability() == null) {
            technician.setAvailability("AVAILABLE");
        }

        return technicianRepository.save(technician);
    }

    // Update technician
    public Technician updateTechnician(Long id, Technician updatedTechnician) {

        Technician existingTechnician = technicianRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Technician not found"));

        Optional<Technician> technicianWithEmail =
                technicianRepository.findByEmail(updatedTechnician.getEmail());

        if (technicianWithEmail.isPresent()
                && !technicianWithEmail.get().getId().equals(id)) {
            throw new IllegalArgumentException("Email already exists!");
        }

        existingTechnician.setName(updatedTechnician.getName());
        existingTechnician.setEmail(updatedTechnician.getEmail());
        existingTechnician.setPhone(updatedTechnician.getPhone());
        existingTechnician.setSpecialization(updatedTechnician.getSpecialization());

        Technician savedTechnician =
                technicianRepository.save(existingTechnician);

        // Automatically calculate availability
        updateTechnicianAvailability(savedTechnician);

        return technicianRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Technician not found"));
    }

    // Automatically calculate technician availability
    public void updateTechnicianAvailability(Technician technician) {

        boolean hasActiveRequests = serviceRequestRepository.findAll()
                .stream()
                .anyMatch(request ->
                        request.getTechnician() != null
                        && request.getTechnician().getId().equals(technician.getId())
                        && !"COMPLETED".equalsIgnoreCase(request.getStatus())
                );

        if (hasActiveRequests) {
            technician.setAvailability("BUSY");
        } else {
            technician.setAvailability("AVAILABLE");
        }

        technicianRepository.save(technician);
    }

    // Delete technician
    public void deleteTechnician(Long id) {

        if (!technicianRepository.existsById(id)) {
            throw new RuntimeException("Technician not found");
        }

        boolean hasAssignedRequests = serviceRequestRepository.findAll()
                .stream()
                .anyMatch(request ->
                        request.getTechnician() != null
                        && request.getTechnician().getId().equals(id)
                );

        if (hasAssignedRequests) {
            throw new IllegalStateException(
                    "Cannot delete technician. Please unassign their service requests first."
            );
        }

        technicianRepository.deleteById(id);
    }
}
