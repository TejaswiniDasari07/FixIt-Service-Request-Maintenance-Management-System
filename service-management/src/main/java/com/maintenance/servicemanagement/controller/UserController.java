package com.maintenance.servicemanagement.controller;

import com.maintenance.servicemanagement.dto.AdminCreateUserDto;
import com.maintenance.servicemanagement.dto.AdminUpdateUserDto;
import com.maintenance.servicemanagement.dto.UserResponseDto;
import com.maintenance.servicemanagement.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<List<UserResponseDto>> getAllUsers() {
        List<UserResponseDto> users = userService.getAllUsers().stream()
                .map(UserResponseDto::from)
                .toList();
        return ResponseEntity.ok(users);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponseDto> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(UserResponseDto.from(userService.getUserById(id)));
    }

    @PostMapping
    public ResponseEntity<UserResponseDto> createUser(@Valid @RequestBody AdminCreateUserDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(UserResponseDto.from(userService.createUser(dto)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserResponseDto> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody AdminUpdateUserDto dto,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(
                UserResponseDto.from(userService.updateUser(id, dto, jwt.getSubject()))
        );
    }
}
