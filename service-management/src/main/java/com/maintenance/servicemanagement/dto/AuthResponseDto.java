package com.maintenance.servicemanagement.dto;

public record AuthResponseDto(
        UserResponseDto user,
        long expiresInSeconds,
        String tokenType
) {
}
