package com.maintenance.servicemanagement.security;

import com.maintenance.servicemanagement.entity.User;
import com.maintenance.servicemanagement.repository.UserRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;

/**
 * Ensures disabled, deleted, or role-changed user accounts lose stale API access
 * immediately, even before their issued JWT expires.
 */
public class EnabledUserJwtValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error DISABLED_ERROR = new OAuth2Error(
            "invalid_token",
            "User account is disabled or no longer exists.",
            null
    );

    private static final OAuth2Error ROLE_CHANGED_ERROR = new OAuth2Error(
            "invalid_token",
            "User role has changed. Please sign in again.",
            null
    );

    private final UserRepository userRepository;

    public EnabledUserJwtValidator(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        String email = jwt.getSubject();
        if (email == null || email.isBlank()) {
            return OAuth2TokenValidatorResult.failure(DISABLED_ERROR);
        }

        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty() || !userOpt.get().isEnabled()) {
            return OAuth2TokenValidatorResult.failure(DISABLED_ERROR);
        }

        String tokenRole = jwt.getClaimAsString("role");
        String currentRole = userOpt.get().getRole().name();
        if (tokenRole == null || !currentRole.equalsIgnoreCase(tokenRole)) {
            return OAuth2TokenValidatorResult.failure(ROLE_CHANGED_ERROR);
        }

        return OAuth2TokenValidatorResult.success();
    }
}
