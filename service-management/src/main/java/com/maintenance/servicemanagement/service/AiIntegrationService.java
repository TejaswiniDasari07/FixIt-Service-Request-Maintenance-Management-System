package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.dto.AiAnalysisResponseDto;
import com.maintenance.servicemanagement.dto.AiAnalyzeRequestDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.*;

@Service
public class AiIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(AiIntegrationService.class);

    private static final Set<String> VALID_PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");

    private static final Map<String, String> LOCATION_TYPE_MAP = Map.ofEntries(
            Map.entry("HOME", "Home"),
            Map.entry("CLASSROOM", "Classroom"),
            Map.entry("LABORATORY", "Laboratory"),
            Map.entry("LAB", "Laboratory"),
            Map.entry("OFFICE", "Office"),
            Map.entry("WASHROOM", "Washroom"),
            Map.entry("RESTROOM", "Washroom"),
            Map.entry("CORRIDOR", "Corridor"),
            Map.entry("HOSTEL", "Hostel"),
            Map.entry("CAFETERIA", "Cafeteria"),
            Map.entry("SERVER_ROOM", "Server Room"),
            Map.entry("SERVER ROOM", "Server Room"),
            Map.entry("OUTDOOR", "Outdoor / Parking"),
            Map.entry("PARKING", "Outdoor / Parking"),
            Map.entry("OUTDOOR_PARKING", "Outdoor / Parking"),
            Map.entry("OUTDOOR / PARKING", "Outdoor / Parking"),
            Map.entry("UTILITY_ROOM", "Utility Room"),
            Map.entry("UTILITY ROOM", "Utility Room")
    );

    private final RestClient aiRestClient;

    public AiIntegrationService(RestClient aiRestClient) {
        this.aiRestClient = aiRestClient;
    }

    public Map<String, Object> checkHealth() {
        try {
            Map<String, Object> health = aiRestClient.get()
                    .uri("/health")
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (health == null || health.isEmpty()) {
                return Map.of("status", "unavailable", "message", "AI service returned an empty health response.");
            }
            return health;
        } catch (RestClientException ex) {
            log.warn("AI service health check failed: {}", ex.getMessage());
            return Map.of("status", "unavailable", "message", "AI service is currently unreachable.");
        }
    }

    /**
     * Calls Flask /predict-category and /predict-priority, validates every field,
     * and degrades gracefully to aiAvailable=false without ever fabricating ML predictions.
     */
    public AiAnalysisResponseDto analyzeComplaint(AiAnalyzeRequestDto input) {
        String description = input.getDescription() != null ? input.getDescription().trim() : "";
        if (description.isEmpty()) {
            return AiAnalysisResponseDto.unavailable("Complaint description is empty.");
        }

        String normalizedLocationType = normalizeLocationType(input.getLocationType());
        int peopleAffected = input.getPeopleAffected() != null ? Math.max(0, input.getPeopleAffected()) : 1;
        boolean safetyConcern = Boolean.TRUE.equals(input.getSafetyConcern());
        boolean essentialInterrupted = Boolean.TRUE.equals(input.getEssentialServiceInterrupted());
        boolean recurringIssue = Boolean.TRUE.equals(input.getRecurringIssue());

        // Step 1: Category classification
        Map<String, Object> catResp;
        try {
            catResp = aiRestClient.post()
                    .uri("/predict-category")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("description", description))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (RestClientException ex) {
            log.warn("AI category service call failed: {}", ex.getMessage());
            return AiAnalysisResponseDto.unavailable(
                    "AI analysis unavailable — the classification service could not be reached."
            );
        }

        String predictedCategory = extractNonBlankString(catResp, "predicted_category");
        if (predictedCategory == null) {
            log.warn("AI category service returned invalid structure (missing predicted_category).");
            return AiAnalysisResponseDto.unavailable(
                    "AI analysis unavailable — received an invalid response from the classification service."
            );
        }

        Double categoryConfidence = extractBoundedConfidence(catResp, "confidence");
        String categoryModelName = extractNonBlankString(catResp, "model_name");
        String categorySource = extractNonBlankString(catResp, "source");
        boolean categoryFallbackUsed = Boolean.TRUE.equals(catResp.get("fallback_used"));
        String categoryFallbackReason = extractNonBlankString(catResp, "fallback_reason");

        // Do not report ML probability if the response was purely a rule-based empty/no-model fallback.
        if (categoryFallbackUsed && "RULE_FALLBACK".equalsIgnoreCase(categorySource)) {
            categoryConfidence = null;
        }

        String categoryForPriority = (input.getCategory() != null && !input.getCategory().isBlank())
                ? input.getCategory().trim()
                : predictedCategory;

        // Step 2: Priority prediction (+ independent safety rules)
        Map<String, Object> priorityPayload = new LinkedHashMap<>();
        priorityPayload.put("description", description);
        priorityPayload.put("category", categoryForPriority);
        priorityPayload.put("location_type", normalizedLocationType);
        priorityPayload.put("people_affected", peopleAffected);
        priorityPayload.put("safety_concern", safetyConcern);
        priorityPayload.put("essential_service_interrupted", essentialInterrupted);
        priorityPayload.put("recurring_issue", recurringIssue);

        Map<String, Object> priResp;
        try {
            priResp = aiRestClient.post()
                    .uri("/predict-priority")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(priorityPayload)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (RestClientException ex) {
            log.warn("AI priority service call failed: {}", ex.getMessage());
            return new AiAnalysisResponseDto(
                    true,
                    predictedCategory,
                    categoryConfidence,
                    categoryModelName,
                    categorySource,
                    categoryFallbackUsed,
                    categoryFallbackReason,
                    null,
                    null,
                    null,
                    null,
                    "Category classified, but priority prediction service was unavailable. Manual priority review required.",
                    null,
                    false,
                    List.of(),
                    List.of(),
                    true,
                    "Partial AI analysis (priority unavailable)"
            );
        }

        String suggestedPriority = extractNonBlankString(priResp, "suggested_priority");
        if (suggestedPriority == null || !VALID_PRIORITIES.contains(suggestedPriority.toUpperCase(Locale.ROOT))) {
            log.warn("AI priority service returned invalid priority value: {}", suggestedPriority);
            return new AiAnalysisResponseDto(
                    true,
                    predictedCategory,
                    categoryConfidence,
                    categoryModelName,
                    categorySource,
                    categoryFallbackUsed,
                    categoryFallbackReason,
                    null,
                    null,
                    null,
                    null,
                    "Category classified, but priority service returned an invalid response. Manual priority review required.",
                    null,
                    false,
                    List.of(),
                    List.of(),
                    true,
                    "Partial AI analysis (invalid priority response)"
            );
        }

        suggestedPriority = suggestedPriority.toUpperCase(Locale.ROOT);
        Double priorityConfidence = extractBoundedConfidence(priResp, "confidence");
        String priorityModelName = extractNonBlankString(priResp, "model_name");
        String prioritySource = extractNonBlankString(priResp, "source");
        String reason = extractNonBlankString(priResp, "reason");
        String emergencyGuidance = extractNonBlankString(priResp, "emergency_guidance");
        boolean safetyEscalated = Boolean.TRUE.equals(priResp.get("safety_escalated"));
        boolean requiresAdminReview = Boolean.TRUE.equals(priResp.get("requires_admin_review"))
                || categoryFallbackUsed
                || safetyEscalated;

        List<Map<String, Object>> triggeredRules = extractRuleList(priResp.get("triggered_rules"));
        List<String> factors = extractStringList(priResp.get("factors"));

        return new AiAnalysisResponseDto(
                true,
                predictedCategory,
                categoryConfidence,
                categoryModelName,
                categorySource,
                categoryFallbackUsed,
                categoryFallbackReason,
                suggestedPriority,
                priorityConfidence,
                priorityModelName,
                prioritySource,
                reason,
                emergencyGuidance,
                safetyEscalated,
                triggeredRules,
                factors,
                requiresAdminReview,
                safetyEscalated ? "Safety escalation triggered" : "AI analysis complete"
        );
    }

    public String normalizeLocationType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Office";
        }
        String key = raw.trim().toUpperCase(Locale.ROOT);
        return LOCATION_TYPE_MAP.getOrDefault(key, raw.trim());
    }

    private String extractNonBlankString(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) {
            return null;
        }
        String val = String.valueOf(map.get(key)).trim();
        return val.isEmpty() ? null : val;
    }

    private Double extractBoundedConfidence(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) {
            return null;
        }
        Object raw = map.get(key);
        if (!(raw instanceof Number num)) {
            return null;
        }
        double val = num.doubleValue();
        if (Double.isNaN(val) || Double.isInfinite(val) || val < 0.0 || val > 1.0) {
            return null;
        }
        return val;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> extractRuleList(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> copy = new LinkedHashMap<>();
                map.forEach((k, v) -> copy.put(String.valueOf(k), v));
                result.add(copy);
            }
        }
        return result;
    }

    private List<String> extractStringList(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (item != null && !String.valueOf(item).isBlank()) {
                result.add(String.valueOf(item));
            }
        }
        return result;
    }
}
