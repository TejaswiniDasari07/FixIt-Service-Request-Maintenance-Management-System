package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.dto.TechnicianRecommendationItemDto;
import com.maintenance.servicemanagement.dto.TechnicianRecommendationResponseDto;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.exception.ResourceNotFoundException;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Transparent rule-based weighted scoring service for technician recommendation.
 *
 * This service intentionally does NOT claim to use machine learning and never
 * fabricates historical technician performance metrics. All workload counts
 * come directly from live MySQL queries.
 */
@Service
public class TechnicianRecommendationService {

    private static final List<String> INACTIVE_STATUSES = List.of("COMPLETED", "CANCELLED");
    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String AVAILABILITY_AVAILABLE = "AVAILABLE";

    private static final Map<String, Set<String>> CATEGORY_ALIASES = Map.of(
            "electrical", Set.of("electrical", "electrician"),
            "plumbing", Set.of("plumbing", "plumber"),
            "hvac", Set.of("hvac", "air conditioning", "ac", "air conditioner"),
            "civil", Set.of("civil", "carpentry", "masonry", "structural"),
            "cleaning", Set.of("cleaning", "housekeeping", "sanitation"),
            "it support", Set.of("it support", "it", "network", "networking", "hardware"),
            "other", Set.of("general maintenance", "other", "general")
    );

    private final ServiceRequestRepository serviceRequestRepository;
    private final TechnicianRepository technicianRepository;

    private final double weightSpecialization;
    private final double weightAvailability;
    private final double weightWorkload;
    private final int maxActiveWorkload;

    public TechnicianRecommendationService(
            ServiceRequestRepository serviceRequestRepository,
            TechnicianRepository technicianRepository,
            @Value("${app.recommendation.weight.specialization:50}") double weightSpecialization,
            @Value("${app.recommendation.weight.availability:25}") double weightAvailability,
            @Value("${app.recommendation.weight.workload:25}") double weightWorkload,
            @Value("${app.recommendation.max-active-workload:5}") int maxActiveWorkload) {
        this.serviceRequestRepository = serviceRequestRepository;
        this.technicianRepository = technicianRepository;
        this.weightSpecialization = weightSpecialization;
        this.weightAvailability = weightAvailability;
        this.weightWorkload = weightWorkload;
        this.maxActiveWorkload = Math.max(1, maxActiveWorkload);
    }

    @Transactional(readOnly = true)
    public TechnicianRecommendationResponseDto recommendForRequest(Long requestId) {
        ServiceRequest request = serviceRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Service request not found: " + requestId));

        String requestCategory = resolveRequestCategory(request);
        List<Technician> allTechnicians = technicianRepository.findAll();

        List<TechnicianRecommendationItemDto> candidates = new ArrayList<>();
        int unavailableMatchingCount = 0;
        int nonMatchingCount = 0;

        double totalWeight = weightSpecialization + weightAvailability + weightWorkload;
        double normFactor = totalWeight > 0 ? 100.0 / totalWeight : 1.0;

        for (Technician tech : allTechnicians) {
            double specMatchRatio = computeSpecializationMatch(tech.getSpecialization(), requestCategory);
            if (specMatchRatio <= 0.0) {
                nonMatchingCount++;
                continue;
            }

            boolean isAvailable = AVAILABILITY_AVAILABLE.equalsIgnoreCase(tech.getAvailability());
            long activeWorkload = serviceRequestRepository
                    .countByTechnicianIdAndStatusNotIn(tech.getId(), INACTIVE_STATUSES);

            // Do not recommend unavailable or already-assigned technicians as normal candidates.
            if (!isAvailable) {
                unavailableMatchingCount++;
                continue;
            }

            long pendingCount = serviceRequestRepository
                    .countByTechnicianIdAndStatusIgnoreCase(tech.getId(), STATUS_PENDING);
            long completedCount = serviceRequestRepository
                    .countByTechnicianIdAndStatusIgnoreCase(tech.getId(), STATUS_COMPLETED);

            double specScore = round1(weightSpecialization * specMatchRatio * normFactor);
            double availScore = round1(weightAvailability * 1.0 * normFactor);
            double workloadRatio = Math.max(0.0, 1.0 - ((double) activeWorkload / maxActiveWorkload));
            double workScore = round1(weightWorkload * workloadRatio * normFactor);
            double totalScore = round1(specScore + availScore + workScore);

            String matchLabel = specMatchRatio >= 1.0
                    ? "Exact specialization match (" + tech.getSpecialization() + ")"
                    : "General maintenance fallback match (" + tech.getSpecialization() + ")";

            String historyNote = completedCount >= 3
                    ? String.format("; %d completed historical request(s) on record", completedCount)
                    : "; insufficient completion history for performance weighting";

            String reason = String.format(
                    "%s; currently AVAILABLE; active workload: %d (pending: %d)%s.",
                    matchLabel, activeWorkload, pendingCount, historyNote
            );

            candidates.add(new TechnicianRecommendationItemDto(
                    tech.getId(),
                    tech.getName(),
                    tech.getSpecialization(),
                    tech.getAvailability(),
                    activeWorkload,
                    pendingCount,
                    completedCount,
                    specScore,
                    availScore,
                    workScore,
                    totalScore,
                    reason
            ));
        }

        // Rank by score desc, then lower active workload, then lower pending count, then completed count desc.
        candidates.sort(Comparator
                .comparingDouble(TechnicianRecommendationItemDto::score).reversed()
                .thenComparingLong(TechnicianRecommendationItemDto::activeWorkload)
                .thenComparingLong(TechnicianRecommendationItemDto::pendingCount)
                .thenComparing(Comparator.comparingLong(TechnicianRecommendationItemDto::completedCount).reversed())
                .thenComparing(TechnicianRecommendationItemDto::technicianName, String.CASE_INSENSITIVE_ORDER));

        String message;
        if (candidates.isEmpty()) {
            if (unavailableMatchingCount > 0) {
                message = String.format(
                        "No available %s technicians right now (%d matching technician(s) are currently unavailable/busy). "
                                + "Manual admin override with a reason is required to assign an unavailable technician.",
                        requestCategory, unavailableMatchingCount
                );
            } else {
                message = String.format(
                        "No suitable technician found for category '%s'. Add a matching technician before assigning.",
                        requestCategory
                );
            }
        } else {
            message = String.format(
                    "Found %d available suitable technician(s) ranked by rule-based weighted scoring.",
                    candidates.size()
            );
        }

        Map<String, Integer> weights = new LinkedHashMap<>();
        weights.put("specialization", (int) Math.round(weightSpecialization));
        weights.put("availability", (int) Math.round(weightAvailability));
        weights.put("workload", (int) Math.round(weightWorkload));

        return new TechnicianRecommendationResponseDto(
                request.getId(),
                requestCategory,
                "RULE_BASED_WEIGHTED_SCORING",
                weights,
                message,
                candidates,
                unavailableMatchingCount,
                nonMatchingCount
        );
    }

    private String resolveRequestCategory(ServiceRequest request) {
        if (request.getCategory() != null && !request.getCategory().isBlank()) {
            return request.getCategory().trim();
        }
        if (request.getPredictedCategory() != null && !request.getPredictedCategory().isBlank()) {
            return request.getPredictedCategory().trim();
        }
        return "Other";
    }

    private double computeSpecializationMatch(String technicianSpec, String requestCategory) {
        if (technicianSpec == null || technicianSpec.isBlank()) {
            return 0.0;
        }
        String spec = technicianSpec.trim().toLowerCase(Locale.ROOT);
        String cat = requestCategory.trim().toLowerCase(Locale.ROOT);

        if (spec.equals(cat)) {
            return 1.0;
        }

        Set<String> aliases = CATEGORY_ALIASES.get(cat);
        if (aliases != null && aliases.contains(spec)) {
            return 1.0;
        }

        // General Maintenance can partially cover non-IT repair categories if no exact match exists.
        if (spec.equals("general maintenance") && !cat.equals("it support")) {
            return 0.5;
        }

        return 0.0;
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
