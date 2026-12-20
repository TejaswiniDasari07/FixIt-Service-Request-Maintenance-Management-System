package com.maintenance.servicemanagement.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.time.LocalDateTime;

public final class SecurityJsonErrorWriter {

    private SecurityJsonErrorWriter() {
    }

    public static void write(HttpServletResponse response, HttpServletRequest request,
                             HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String json = String.format(
                "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"message\":\"%s\",\"path\":\"%s\",\"validationErrors\":null}",
                escape(LocalDateTime.now().toString()),
                status.value(),
                escape(status.getReasonPhrase()),
                escape(message),
                escape(request.getRequestURI())
        );
        response.getWriter().write(json);
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static AuthenticationEntryPoint authenticationEntryPoint() {
        return (HttpServletRequest request, HttpServletResponse response, AuthenticationException ex) ->
                write(response, request, HttpStatus.UNAUTHORIZED,
                        "Authentication required or token is invalid/expired.");
    }

    public static AccessDeniedHandler accessDeniedHandler() {
        return (HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex) ->
                write(response, request, HttpStatus.FORBIDDEN,
                        "You do not have permission to access this resource.");
    }
}
