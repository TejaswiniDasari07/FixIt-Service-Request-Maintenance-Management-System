package com.maintenance.servicemanagement.dto;

import java.util.List;
import java.util.Map;

public record AiAnalysisResponseDto(
        boolean aiAvailable,
        String predictedCategory,
        Double categoryConfidence,
        String categoryModelName,
        String categorySource,
        boolean categoryFallbackUsed,
        String categoryFallbackReason,
        String suggestedPriority,
        Double priorityConfidence,
        String priorityModelName,
        String prioritySource,
        String reason,
        String emergencyGuidance,
        boolean safetyEscalated,
        List<Map<String, Object>> triggeredRules,
        List<String> factors,
        boolean requiresAdminReview,
        String statusMessage
) {
    public static AiAnalysisResponseDto unavailable(String message) {
        return new AiAnalysisResponseDto(
                false,
                null,
                null,
                null,
                null,
                false,
                null,
                null,
                null,
                null,
                null,
                message,
                null,
                false,
                List.of(),
                List.of(),
                true,
                "AI analysis unavailable"
        );
    }
}
