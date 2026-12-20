package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.dto.AdminCreateUserDto;
import com.maintenance.servicemanagement.dto.AdminUpdateUserDto;
import com.maintenance.servicemanagement.entity.Role;
import com.maintenance.servicemanagement.entity.User;
import com.maintenance.servicemanagement.exception.BadRequestException;
import com.maintenance.servicemanagement.exception.ConflictException;
import com.maintenance.servicemanagement.exception.ResourceNotFoundException;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import com.maintenance.servicemanagement.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final TechnicianRepository technicianRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            TechnicianRepository technicianRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.technicianRepository = technicianRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    @Transactional
    public User createUser(AdminCreateUserDto dto) {
        String normalizedEmail = dto.getEmail().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(dto.getFullName().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setPhone(dto.getPhone() != null && !dto.getPhone().isBlank() ? dto.getPhone().trim() : null);
        user.setRole(dto.getRole());
        user.setEnabled(dto.getEnabled() == null || dto.getEnabled());

        User saved = userRepository.save(user);
        linkTechnicianProfileIfMatching(saved);
        return saved;
    }

    @Transactional
    public User updateUser(Long id, AdminUpdateUserDto dto, String actingAdminEmail) {
        User user = getUserById(id);

        boolean isSelf = user.getEmail().equalsIgnoreCase(actingAdminEmail);
        if (isSelf && Boolean.FALSE.equals(dto.getEnabled())) {
            throw new BadRequestException("You cannot disable your own account.");
        }
        if (isSelf && dto.getRole() != null && dto.getRole() != Role.ADMIN) {
            throw new BadRequestException("You cannot remove your own ADMIN role.");
        }

        if (dto.getFullName() != null && !dto.getFullName().isBlank()) {
            user.setFullName(dto.getFullName().trim());
        }
        if (dto.getPhone() != null) {
            user.setPhone(dto.getPhone().isBlank() ? null : dto.getPhone().trim());
        }
        if (dto.getRole() != null) {
            user.setRole(dto.getRole());
        }
        if (dto.getEnabled() != null) {
            user.setEnabled(dto.getEnabled());
        }

        User saved = userRepository.save(user);
        linkTechnicianProfileIfMatching(saved);
        return saved;
    }

    private void linkTechnicianProfileIfMatching(User user) {
        if (user.getRole() != Role.TECHNICIAN) {
            return;
        }
        technicianRepository.findByEmail(user.getEmail()).ifPresent(tech -> {
            if (tech.getUser() == null) {
                tech.setUser(user);
                technicianRepository.save(tech);
            }
        });
    }
}
