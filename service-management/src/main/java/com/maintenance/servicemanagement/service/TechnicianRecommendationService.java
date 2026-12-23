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

    private static final Map<String, Set<String>> CATEGORY_ALIASES = Map.ofEntries(
            Map.entry("electrical", Set.of("electrical", "electrician", "electrical maintenance", "generator")),
            Map.entry("plumbing", Set.of("plumbing", "plumber", "sanitary", "water supply")),
            Map.entry("hvac", Set.of("hvac", "air conditioning", "ac", "air conditioner", "refrigeration")),
            Map.entry("hvac / air conditioning", Set.of("hvac", "air conditioning", "ac", "air conditioner", "refrigeration")),
            Map.entry("civil", Set.of("civil", "civil / building maintenance", "building maintenance", "carpentry", "carpenter", "painter", "painting", "masonry", "mason", "structural")),
            Map.entry("civil / building maintenance", Set.of("civil", "civil / building maintenance", "building maintenance", "carpentry", "carpenter", "painter", "painting", "masonry", "mason", "structural")),
            Map.entry("cleaning", Set.of("cleaning", "cleaning and sanitation", "housekeeping", "sanitation", "deep cleaning", "waste management")),
            Map.entry("cleaning and sanitation", Set.of("cleaning", "cleaning and sanitation", "housekeeping", "sanitation", "deep cleaning", "waste management")),
            Map.entry("it support", Set.of("it support", "it", "computer", "network", "networking", "hardware", "software support")),
            Map.entry("security and safety", Set.of("security and safety", "security", "safety", "cctv", "fire safety", "access control")),
            Map.entry("general maintenance", Set.of("general maintenance", "equipment maintenance", "facility maintenance", "general")),
            Map.entry("other", Set.of("general maintenance", "equipment maintenance", "facility maintenance", "other", "general"))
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
        return computeRecommendations(request, false);
    }

    /**
     * Exact-category recommendation pass used during automatic assignment so an
     * unrelated or general-maintenance technician is never auto-assigned to a
     * specialized complaint when all matching specialists are unavailable.
     */
    @Transactional(readOnly = true)
    public TechnicianRecommendationResponseDto recommendExactForAutoAssignment(ServiceRequest request) {
        return computeRecommendations(request, true);
    }

    private TechnicianRecommendationResponseDto computeRecommendations(
            ServiceRequest request, boolean exactCategoryOnly) {

        String requestCategory = resolveRequestCategory(request);
        String complaintText = buildComplaintText(request);
        List<Technician> allTechnicians = technicianRepository.findAll();

        List<TechnicianRecommendationItemDto> candidates = new ArrayList<>();
        Map<Long, Integer> keywordRelevance = new HashMap<>();
        int unavailableMatchingCount = 0;
        int nonMatchingCount = 0;

        double totalWeight = weightSpecialization + weightAvailability + weightWorkload;
        double normFactor = totalWeight > 0 ? 100.0 / totalWeight : 1.0;

        for (Technician tech : allTechnicians) {
            double specMatchRatio = computeSpecializationMatch(tech.getSpecialization(), requestCategory);
            if (specMatchRatio <= 0.0 || (exactCategoryOnly && specMatchRatio < 1.0)) {
                nonMatchingCount++;
                continue;
            }

            boolean accountActive = tech.getUser() == null || tech.getUser().isEnabled();
            boolean isAvailable = AVAILABILITY_AVAILABLE.equalsIgnoreCase(tech.getAvailability()) && accountActive;
            long activeWorkload = serviceRequestRepository
                    .countByTechnicianIdAndStatusNotIn(tech.getId(), INACTIVE_STATUSES);

            // Do not recommend disabled, unavailable, or busy technicians as normal candidates.
            if (!isAvailable) {
                unavailableMatchingCount++;
                continue;
            }

            long pendingCount = serviceRequestRepository
                    .countByTechnicianIdAndStatusIgnoreCase(tech.getId(), STATUS_PENDING);
            long completedCount = serviceRequestRepository
                    .countByTechnicianIdAndStatusIgnoreCase(tech.getId(), STATUS_COMPLETED);

            int relevanceHits = computeSubRoleRelevance(tech, complaintText);
            keywordRelevance.put(tech.getId(), relevanceHits);

            double specScore = round1(weightSpecialization * specMatchRatio * normFactor);
            double availScore = round1(weightAvailability * 1.0 * normFactor);
            double workloadRatio = Math.max(0.0, 1.0 - ((double) activeWorkload / maxActiveWorkload));
            double workScore = round1(weightWorkload * workloadRatio * normFactor);
            double totalScore = round1(specScore + availScore + workScore);

            String roleLabel = (tech.getRoleTitle() != null && !tech.getRoleTitle().isBlank())
                    ? tech.getRoleTitle().trim()
                    : tech.getSpecialization();

            String matchLabel = specMatchRatio >= 1.0
                    ? "Exact specialization match (" + roleLabel + ")"
                    : "General maintenance fallback match (" + roleLabel + ")";

            String relevanceNote = relevanceHits > 0
                    ? String.format("; %d skill keyword match(es)", relevanceHits)
                    : "";

            String historyNote = completedCount >= 3
                    ? String.format("; %d completed historical request(s) on record", completedCount)
                    : "; insufficient completion history for performance weighting";

            String reason = String.format(
                    "%s; currently AVAILABLE; active workload: %d (pending: %d)%s%s.",
                    matchLabel, activeWorkload, pendingCount, relevanceNote, historyNote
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

        // Rank by weighted score desc, then sub-role keyword relevance desc, then lower workload,
        // then lower pending count, then higher completed count, then name.
        candidates.sort(Comparator
                .comparingDouble(TechnicianRecommendationItemDto::score).reversed()
                .thenComparing(Comparator.comparingInt(
                        (TechnicianRecommendationItemDto c) -> keywordRelevance.getOrDefault(c.technicianId(), 0)
                ).reversed())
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

    private String buildComplaintText(ServiceRequest request) {
        String title = request.getTitle() != null ? request.getTitle() : "";
        String desc = request.getDescription() != null ? request.getDescription() : "";
        return (title + " " + desc).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s-]", " ");
    }

    private int computeSubRoleRelevance(Technician tech, String complaintText) {
        if (complaintText.isBlank()) {
            return 0;
        }
        Set<String> complaintTokens = new HashSet<>();
        for (String tok : complaintText.split("[\\s-]+")) {
            if (tok.length() >= 3 && !STOP_WORDS.contains(tok)) {
                complaintTokens.add(tok);
            }
        }
        if (complaintTokens.isEmpty()) {
            return 0;
        }

        String roleText = (tech.getRoleTitle() != null ? tech.getRoleTitle() : "").toLowerCase(Locale.ROOT);
        String skillsText = (tech.getSkills() != null ? tech.getSkills() : "").toLowerCase(Locale.ROOT);

        int score = 0;
        // Strongly reward role title matches (e.g., "wifi"->"network", "computer"->"computer", "cctv"->"cctv")
        for (String tok : complaintTokens) {
            if (roleText.contains(tok)) {
                score += 4;
            }
            if (skillsText.contains(tok)) {
                score += 2;
            }
        }
        // Handle hyphenated/alternate terms like "wifi" vs "wi-fi"
        if (complaintText.contains("wi fi") || complaintText.contains("wifi")) {
            if (skillsText.contains("wi-fi") || skillsText.contains("wifi") || roleText.contains("network")) {
                score += 5;
            }
        }
        if (complaintText.contains("ac ") || complaintText.startsWith("ac") || complaintText.contains("air condition")) {
            if (roleText.startsWith("ac ") || roleText.contains("ac technician")) {
                score += 5;
            }
        }
        return score;
    }

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "not", "with", "that", "this", "from", "have", "has",
            "are", "was", "were", "working", "broken", "issue", "problem", "need", "needs",
            "please", "help", "very", "room", "block", "floor", "near", "office", "hall",
            "technician", "maintenance", "repair", "repairs", "system", "systems"
    );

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

        // General Maintenance can partially cover non-IT, non-Security categories if no exact match exists.
        if (spec.equals("general maintenance")
                && !cat.equals("it support")
                && !cat.equals("security and safety")) {
            return 0.5;
        }

        return 0.0;
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
