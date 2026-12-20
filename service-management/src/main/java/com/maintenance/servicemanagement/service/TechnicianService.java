package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.dto.TechnicianInputDto;
import com.maintenance.servicemanagement.entity.Role;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.entity.User;
import com.maintenance.servicemanagement.exception.ConflictException;
import com.maintenance.servicemanagement.exception.ResourceNotFoundException;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import com.maintenance.servicemanagement.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class TechnicianService {

    private static final String AVAILABILITY_AVAILABLE = "AVAILABLE";
    private static final String AVAILABILITY_BUSY = "BUSY";
    private static final List<String> INACTIVE_STATUSES = List.of("COMPLETED", "CANCELLED");

    private final TechnicianRepository technicianRepository;
    private final ServiceRequestRepository serviceRequestRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public TechnicianService(
            TechnicianRepository technicianRepository,
            ServiceRequestRepository serviceRequestRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.technicianRepository = technicianRepository;
        this.serviceRequestRepository = serviceRequestRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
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

        String initialPassword = dto.getInitialPassword();
        if (initialPassword != null && !initialPassword.isBlank()) {
            User existingUser = userRepository.findByEmail(normalizedEmail).orElse(null);
            if (existingUser != null) {
                if (existingUser.getRole() != Role.TECHNICIAN) {
                    throw new ConflictException(
                            "An account with this email already exists with role " + existingUser.getRole() + "."
                    );
                }
                if (technicianRepository.findByUserId(existingUser.getId()).isPresent()) {
                    throw new ConflictException("This technician login account is already linked.");
                }
                technician.setUser(existingUser);
            } else {
                User techUser = new User();
                techUser.setFullName(dto.getName().trim());
                techUser.setEmail(normalizedEmail);
                techUser.setPhone(dto.getPhone().trim());
                techUser.setPassword(passwordEncoder.encode(initialPassword));
                techUser.setRole(Role.TECHNICIAN);
                techUser.setEnabled(true);
                technician.setUser(userRepository.save(techUser));
            }
        } else {
            linkUserIfMatching(technician);
        }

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
        linkUserIfMatching(existingTechnician);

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
                .existsByTechnicianIdAndStatusNotIn(technician.getId(), INACTIVE_STATUSES);

        String targetAvailability = hasActiveRequests ? AVAILABILITY_BUSY : AVAILABILITY_AVAILABLE;
        if (!targetAvailability.equals(technician.getAvailability())) {
            technician.setAvailability(targetAvailability);
            technicianRepository.save(technician);
        }
    }

    @Transactional
    public Technician createLoginForTechnician(Long id, String password) {
        Technician technician = getTechnicianById(id);

        if (technician.getUser() != null) {
            throw new ConflictException("This technician already has a linked login account.");
        }

        if (technician.getEmail() == null || technician.getEmail().isBlank()) {
            throw new ConflictException("Technician must have an email address before creating a login.");
        }

        String normalizedEmail = normalizeEmail(technician.getEmail());
        User existingUser = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (existingUser != null) {
            if (existingUser.getRole() != Role.TECHNICIAN) {
                throw new ConflictException(
                        "An account with this email already exists with role " + existingUser.getRole() + "."
                );
            }
            if (technicianRepository.findByUserId(existingUser.getId()).isPresent()) {
                throw new ConflictException("This technician login account is already linked.");
            }
            technician.setUser(existingUser);
        } else {
            User techUser = new User();
            techUser.setFullName(technician.getName() != null ? technician.getName().trim() : normalizedEmail);
            techUser.setEmail(normalizedEmail);
            techUser.setPhone(technician.getPhone());
            techUser.setPassword(passwordEncoder.encode(password));
            techUser.setRole(Role.TECHNICIAN);
            techUser.setEnabled(true);
            technician.setUser(userRepository.save(techUser));
        }

        return technicianRepository.save(technician);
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

    private void linkUserIfMatching(Technician technician) {
        if (technician.getUser() != null) {
            return;
        }
        userRepository.findByEmail(technician.getEmail()).ifPresent(user -> {
            if (user.getRole() == Role.TECHNICIAN
                    && technicianRepository.findByUserId(user.getId()).isEmpty()) {
                technician.setUser(user);
            }
        });
    }
}
