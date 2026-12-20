package com.maintenance.servicemanagement.dto;

public record TechnicianRecommendationItemDto(
        Long technicianId,
        String technicianName,
        String specialization,
        String availability,
        long activeWorkload,
        long pendingCount,
        long completedCount,
        double specializationScore,
        double availabilityScore,
        double workloadScore,
        double score,
        String reason
) {
}
