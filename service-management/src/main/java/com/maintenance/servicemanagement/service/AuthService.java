package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.dto.LoginRequestDto;
import com.maintenance.servicemanagement.dto.RegisterRequestDto;
import com.maintenance.servicemanagement.entity.Role;
import com.maintenance.servicemanagement.entity.User;
import com.maintenance.servicemanagement.exception.ConflictException;
import com.maintenance.servicemanagement.exception.ResourceNotFoundException;
import com.maintenance.servicemanagement.exception.UnauthorizedException;
import com.maintenance.servicemanagement.repository.UserRepository;
import com.maintenance.servicemanagement.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public User register(RegisterRequestDto dto) {
        String normalizedEmail = normalizeEmail(dto.getEmail());

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(dto.getFullName().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setPhone(dto.getPhone() != null && !dto.getPhone().isBlank() ? dto.getPhone().trim() : null);
        // Self-registration always creates a standard USER account.
        user.setRole(Role.USER);
        user.setEnabled(true);

        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public User authenticate(LoginRequestDto dto) {
        String normalizedEmail = normalizeEmail(dto.getEmail());

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password."));

        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new UnauthorizedException("Invalid email or password.");
        }

        if (!user.isEnabled()) {
            throw new UnauthorizedException("Your account is disabled. Please contact an administrator.");
        }

        return user;
    }

    @Transactional(readOnly = true)
    public User getUserByEmail(String email) {
        return userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    public String issueToken(User user) {
        return jwtService.generateToken(user);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
