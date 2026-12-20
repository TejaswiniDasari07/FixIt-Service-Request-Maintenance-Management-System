package com.maintenance.servicemanagement.controller;

import com.maintenance.servicemanagement.dto.AuthResponseDto;
import com.maintenance.servicemanagement.dto.LoginRequestDto;
import com.maintenance.servicemanagement.dto.RegisterRequestDto;
import com.maintenance.servicemanagement.dto.UserResponseDto;
import com.maintenance.servicemanagement.entity.User;
import com.maintenance.servicemanagement.security.JwtService;
import com.maintenance.servicemanagement.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponseDto> register(@Valid @RequestBody RegisterRequestDto dto) {
        User user = authService.register(dto);
        String token = authService.issueToken(user);
        ResponseCookie cookie = jwtService.buildAuthCookie(token);

        AuthResponseDto body = new AuthResponseDto(
                UserResponseDto.from(user),
                jwtService.getExpirationSeconds(),
                "Cookie"
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(body);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDto> login(@Valid @RequestBody LoginRequestDto dto) {
        User user = authService.authenticate(dto);
        String token = authService.issueToken(user);
        ResponseCookie cookie = jwtService.buildAuthCookie(token);

        AuthResponseDto body = new AuthResponseDto(
                UserResponseDto.from(user),
                jwtService.getExpirationSeconds(),
                "Cookie"
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(body);
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout() {
        ResponseCookie cleared = jwtService.buildLogoutCookie();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cleared.toString())
                .body("Logged out successfully.");
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponseDto> me(@AuthenticationPrincipal Jwt jwt) {
        User user = authService.getUserByEmail(jwt.getSubject());
        return ResponseEntity.ok(UserResponseDto.from(user));
    }
}
