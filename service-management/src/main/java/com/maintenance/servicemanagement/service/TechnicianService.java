package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.dto.TechnicianInputDto;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.exception.ConflictException;
import com.maintenance.servicemanagement.exception.ResourceNotFoundException;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class TechnicianService {

    private static final String AVAILABILITY_AVAILABLE = "AVAILABLE";
    private static final String AVAILABILITY_BUSY = "BUSY";
    private static final String STATUS_COMPLETED = "COMPLETED";

    private final TechnicianRepository technicianRepository;
    private final ServiceRequestRepository serviceRequestRepository;

    public TechnicianService(
            TechnicianRepository technicianRepository,
            ServiceRequestRepository serviceRequestRepository) {
        this.technicianRepository = technicianRepository;
        this.serviceRequestRepository = serviceRequestRepository;
    }

    @Transactional(readOnly = true)
    public List<Technician> getAllTechnicians() {
        return technicianRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Technician getTechnicianById(Long id) {
        return technicianRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Technician not found: " + id));
    }

    @Transactional
    public Technician addTechnician(TechnicianInputDto dto) {
        String normalizedEmail = normalizeEmail(dto.getEmail());

        if (technicianRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("Email already exists!");
        }

        Technician technician = new Technician();
        technician.setName(dto.getName().trim());
        technician.setEmail(normalizedEmail);
        technician.setPhone(dto.getPhone().trim());
        technician.setSpecialization(dto.getSpecialization().trim());
        // New technicians have no active assigned requests yet.
        technician.setAvailability(AVAILABILITY_AVAILABLE);

        return technicianRepository.save(technician);
    }

    @Transactional
    public Technician updateTechnician(Long id, TechnicianInputDto dto) {
        Technician existingTechnician = getTechnicianById(id);
        String normalizedEmail = normalizeEmail(dto.getEmail());

        if (technicianRepository.existsByEmailAndIdNot(normalizedEmail, id)) {
            throw new ConflictException("Email already exists!");
        }

        existingTechnician.setName(dto.getName().trim());
        existingTechnician.setEmail(normalizedEmail);
        existingTechnician.setPhone(dto.getPhone().trim());
        existingTechnician.setSpecialization(dto.getSpecialization().trim());

        Technician savedTechnician = technicianRepository.save(existingTechnician);
        updateTechnicianAvailability(savedTechnician);
        return savedTechnician;
    }

    /**
     * Single source of truth for technician availability, computed via an indexed
     * EXISTS query instead of loading all service requests into memory.
     */
    @Transactional
    public void updateTechnicianAvailability(Technician technician) {
        boolean hasActiveRequests = serviceRequestRepository
                .existsByTechnicianIdAndStatusNotIgnoreCase(technician.getId(), STATUS_COMPLETED);

        String targetAvailability = hasActiveRequests ? AVAILABILITY_BUSY : AVAILABILITY_AVAILABLE;
        if (!targetAvailability.equals(technician.getAvailability())) {
            technician.setAvailability(targetAvailability);
            technicianRepository.save(technician);
        }
    }

    @Transactional
    public void deleteTechnician(Long id) {
        if (!technicianRepository.existsById(id)) {
            throw new ResourceNotFoundException("Technician not found: " + id);
        }

        if (serviceRequestRepository.existsByTechnicianId(id)) {
            throw new ConflictException(
                    "Cannot delete technician. Please unassign their service requests first."
            );
        }

        technicianRepository.deleteById(id);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
