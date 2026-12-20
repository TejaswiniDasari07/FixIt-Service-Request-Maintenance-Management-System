package com.maintenance.servicemanagement.dto;

import java.util.List;
import java.util.Map;

public record TechnicianRecommendationResponseDto(
        Long requestId,
        String requestCategory,
        String algorithm,
        Map<String, Integer> weights,
        String message,
        List<TechnicianRecommendationItemDto> recommendations,
        int unavailableMatchingCount,
        int nonMatchingCount
) {
}
