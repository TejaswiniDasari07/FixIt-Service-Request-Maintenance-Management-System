package com.maintenance.servicemanagement.config;

import com.maintenance.servicemanagement.repository.UserRepository;
import com.maintenance.servicemanagement.security.CookieOrHeaderBearerTokenResolver;
import com.maintenance.servicemanagement.security.EnabledUserJwtValidator;
import com.maintenance.servicemanagement.security.SecurityJsonErrorWriter;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Value("${app.cors.allowed-origins:http://localhost:5173}")
    private String allowedOrigins;

    @Value("${app.jwt.secret:}")
    private String jwtSecret;

    @Value("${app.jwt.issuer:service-management}")
    private String jwtIssuer;

    @Value("${app.jwt.cookie-name:ACCESS_TOKEN}")
    private String jwtCookieName;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecretKey jwtSecretKey() {
        byte[] keyBytes;
        if (jwtSecret == null || jwtSecret.isBlank()) {
            log.warn("app.jwt.secret is not set — generating an ephemeral random HS256 key. "
                    + "Set JWT_SECRET or configure application-local.properties for persistent tokens.");
            keyBytes = new byte[48];
            new SecureRandom().nextBytes(keyBytes);
        } else {
            keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
            if (keyBytes.length < 32) {
                throw new IllegalStateException("app.jwt.secret must be at least 32 bytes for HS256.");
            }
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSecretKey, UserRepository userRepository) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        OAuth2TokenValidator<Jwt> withIssuer = JwtValidators.createDefaultWithIssuer(jwtIssuer);
        OAuth2TokenValidator<Jwt> enabledUser = new EnabledUserJwtValidator(userRepository);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(withIssuer, enabledUser));
        return decoder;
    }

    @Bean
    public BearerTokenResolver bearerTokenResolver() {
        return new CookieOrHeaderBearerTokenResolver(jwtCookieName);
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
        authoritiesConverter.setAuthoritiesClaimName("role");
        authoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
        return converter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            BearerTokenResolver bearerTokenResolver,
            JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {

        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session ->
                    session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                    .authenticationEntryPoint(SecurityJsonErrorWriter.authenticationEntryPoint())
                    .accessDeniedHandler(SecurityJsonErrorWriter.accessDeniedHandler()))
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                    .requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/logout").permitAll()
                    .requestMatchers("/api/auth/me").authenticated()
                    .requestMatchers("/api/ai/health").authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/ai/analyze").hasAnyRole("ADMIN", "USER")
                    .requestMatchers("/api/users/**").hasRole("ADMIN")
                    .requestMatchers("/api/technicians/**").hasRole("ADMIN")
                    .requestMatchers("/api/analytics/**").hasRole("ADMIN")
                    .requestMatchers("/api/reports/**").hasRole("ADMIN")
                    .requestMatchers("/api/requests/*/assign/**", "/api/requests/*/unassign", "/api/requests/*/ai-review").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/requests").hasAnyRole("ADMIN", "USER")
                    .requestMatchers(HttpMethod.PUT, "/api/requests/*/notes").hasAnyRole("ADMIN", "TECHNICIAN")
                    .requestMatchers(HttpMethod.DELETE, "/api/requests/*").hasAnyRole("ADMIN", "USER")
                    .requestMatchers("/api/requests/**").authenticated()
                    .anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2
                    .bearerTokenResolver(bearerTokenResolver)
                    .authenticationEntryPoint(SecurityJsonErrorWriter.authenticationEntryPoint())
                    .accessDeniedHandler(SecurityJsonErrorWriter.accessDeniedHandler())
                    .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();

        configuration.setAllowedOrigins(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
