package com.maintenance.servicemanagement.dto;

import com.maintenance.servicemanagement.entity.Role;
import com.maintenance.servicemanagement.entity.User;

import java.time.LocalDateTime;

public record UserResponseDto(
        Long id,
        String fullName,
        String email,
        String phone,
        Role role,
        boolean enabled,
        LocalDateTime createdAt
) {
    public static UserResponseDto from(User user) {
        return new UserResponseDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.isEnabled(),
                user.getCreatedAt()
        );
    }
}
