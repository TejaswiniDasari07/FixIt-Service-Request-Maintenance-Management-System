package com.maintenance.servicemanagement.service;

import com.maintenance.servicemanagement.entity.AiClassificationLog;
import com.maintenance.servicemanagement.entity.ServiceRequest;
import com.maintenance.servicemanagement.entity.Technician;
import com.maintenance.servicemanagement.exception.BadRequestException;
import com.maintenance.servicemanagement.repository.AiClassificationLogRepository;
import com.maintenance.servicemanagement.repository.ServiceRequestRepository;
import com.maintenance.servicemanagement.repository.TechnicianRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.util.*;

@Service
public class AnalyticsService {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final ServiceRequestRepository requestRepository;
    private final TechnicianRepository technicianRepository;
    private final AiClassificationLogRepository aiLogRepository;

    public AnalyticsService(
            ServiceRequestRepository requestRepository,
            TechnicianRepository technicianRepository,
            AiClassificationLogRepository aiLogRepository) {
        this.requestRepository = requestRepository;
        this.technicianRepository = technicianRepository;
        this.aiLogRepository = aiLogRepository;
    }

    public record DateRange(LocalDateTime start, LocalDateTime end, LocalDate startDate, LocalDate endDate) {
        public String label() {
            if (startDate == null && endDate == null) {
                return "All Time";
            }
            String s = startDate != null ? startDate.toString() : "Beginning";
            String e = endDate != null ? endDate.toString() : "Today";
            return s + " to " + e;
        }
    }

    public DateRange resolveDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BadRequestException("startDate cannot be after endDate.");
        }
        LocalDateTime start = startDate != null ? startDate.atStartOfDay() : null;
        LocalDateTime end = endDate != null ? endDate.atTime(LocalTime.MAX) : null;
        return new DateRange(start, end, startDate, endDate);
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> loadFilteredRequests(DateRange range) {
        return requestRepository.findWithinRange(range.start(), range.end());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getOverview(LocalDate startDate, LocalDate endDate) {
        DateRange range = resolveDateRange(startDate, endDate);
        List<ServiceRequest> requests = loadFilteredRequests(range);
        List<Technician> technicians = technicianRepository.findAll();

        long pending = countStatus(requests, "PENDING");
        long inProgress = countStatus(requests, "IN_PROGRESS");
        long completed = countStatus(requests, "COMPLETED");
        long cancelled = countStatus(requests, "CANCELLED");
        long high = countPriority(requests, "HIGH");
        long critical = countPriority(requests, "CRITICAL");
        long open = pending + inProgress;

        long availTechs = technicians.stream()
                .filter(t -> "AVAILABLE".equalsIgnoreCase(t.getAvailability()))
                .count();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("dateRange", range.label());
        result.put("totalRequests", (long) requests.size());
        result.put("pendingRequests", pending);
        result.put("inProgressRequests", inProgress);
        result.put("completedRequests", completed);
        result.put("cancelledRequests", cancelled);
        result.put("openRequests", open);
        result.put("highPriorityRequests", high);
        result.put("criticalPriorityRequests", critical);
        result.put("totalTechnicians", (long) technicians.size());
        result.put("availableTechnicians", availTechs);
        result.put("busyTechnicians", (long) technicians.size() - availTechs);
        return result;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getRequestsByStatus(LocalDate startDate, LocalDate endDate) {
        List<ServiceRequest> requests = loadFilteredRequests(resolveDateRange(startDate, endDate));
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String status : List.of("PENDING", "IN_PROGRESS", "COMPLETED", "CANCELLED")) {
            counts.put(status, 0L);
        }
        for (ServiceRequest r : requests) {
            String key = r.getStatus() != null && !r.getStatus().isBlank()
                    ? r.getStatus().trim().toUpperCase(Locale.ROOT)
                    : "UNKNOWN";
            counts.merge(key, 1L, Long::sum);
        }
        return toLabelCountList(counts);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getRequestsByCategory(LocalDate startDate, LocalDate endDate) {
        List<ServiceRequest> requests = loadFilteredRequests(resolveDateRange(startDate, endDate));
        Map<String, Long> counts = new TreeMap<>();
        for (ServiceRequest r : requests) {
            String cat = (r.getCategory() != null && !r.getCategory().isBlank())
                    ? r.getCategory().trim()
                    : (r.getPredictedCategory() != null && !r.getPredictedCategory().isBlank()
                        ? r.getPredictedCategory().trim()
                        : "Uncategorized");
            counts.merge(cat, 1L, Long::sum);
        }
        return toLabelCountList(counts);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getRequestsByPriority(LocalDate startDate, LocalDate endDate) {
        List<ServiceRequest> requests = loadFilteredRequests(resolveDateRange(startDate, endDate));
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String priority : List.of("LOW", "MEDIUM", "HIGH", "CRITICAL")) {
            counts.put(priority, 0L);
        }
        for (ServiceRequest r : requests) {
            String key = r.getPriority() != null && !r.getPriority().isBlank()
                    ? r.getPriority().trim().toUpperCase(Locale.ROOT)
                    : "UNSPECIFIED";
            counts.merge(key, 1L, Long::sum);
        }
        return toLabelCountList(counts);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getRequestsByLocationType(LocalDate startDate, LocalDate endDate) {
        List<ServiceRequest> requests = loadFilteredRequests(resolveDateRange(startDate, endDate));
        Map<String, Long> counts = new TreeMap<>();
        for (ServiceRequest r : requests) {
            String key = r.getLocationType() != null && !r.getLocationType().isBlank()
                    ? r.getLocationType().trim()
                    : "Unspecified";
            counts.merge(key, 1L, Long::sum);
        }
        return toLabelCountList(counts);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMonthlyTrends(LocalDate startDate, LocalDate endDate) {
        List<ServiceRequest> requests = loadFilteredRequests(resolveDateRange(startDate, endDate));
        return aggregateTrends(requests, dt -> dt.format(MONTH_FMT));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getWeeklyTrends(LocalDate startDate, LocalDate endDate) {
        List<ServiceRequest> requests = loadFilteredRequests(resolveDateRange(startDate, endDate));
        WeekFields wf = WeekFields.ISO;
        return aggregateTrends(requests, dt -> {
            int year = dt.get(wf.weekBasedYear());
            int week = dt.get(wf.weekOfWeekBasedYear());
            return String.format("%d-W%02d", year, week);
        });
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getTechnicianPerformance(LocalDate startDate, LocalDate endDate) {
        List<ServiceRequest> requests = loadFilteredRequests(resolveDateRange(startDate, endDate));
        List<Technician> technicians = technicianRepository.findAll();

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Technician tech : technicians) {
            List<ServiceRequest> assigned = requests.stream()
                    .filter(r -> r.getTechnician() != null && tech.getId().equals(r.getTechnician().getId()))
                    .toList();

            long totalAssigned = assigned.size();
            long pending = countStatus(assigned, "PENDING");
            long active = assigned.stream()
                    .filter(r -> {
                        String s = r.getStatus() != null ? r.getStatus().toUpperCase(Locale.ROOT) : "";
                        return !"COMPLETED".equals(s) && !"CANCELLED".equals(s);
                    })
                    .count();
            long completed = countStatus(assigned, "COMPLETED");

            List<Double> resolutionHours = assigned.stream()
                    .filter(r -> "COMPLETED".equalsIgnoreCase(r.getStatus())
                            && r.getCreatedAt() != null
                            && r.getResolvedAt() != null
                            && !r.getResolvedAt().isBefore(r.getCreatedAt()))
                    .map(r -> Duration.between(r.getCreatedAt(), r.getResolvedAt()).toMinutes() / 60.0)
                    .toList();

            Double avgHours = resolutionHours.isEmpty()
                    ? null
                    : round2(resolutionHours.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));

            String historyNote;
            if (completed == 0) {
                historyNote = "No completed requests in selected period";
            } else if (resolutionHours.isEmpty()) {
                historyNote = "Legacy completed requests lack resolution timestamps";
            } else if (resolutionHours.size() < 3) {
                historyNote = "Limited sample (" + resolutionHours.size() + " timed completion(s)); avoid ranking comparisons";
            } else {
                historyNote = "Based on " + resolutionHours.size() + " timed completion(s)";
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("technicianId", tech.getId());
            row.put("technicianName", tech.getName());
            row.put("specialization", tech.getSpecialization());
            row.put("availability", tech.getAvailability());
            row.put("totalAssigned", totalAssigned);
            row.put("activeWorkload", active);
            row.put("pendingCount", pending);
            row.put("completedCount", completed);
            row.put("timedCompletionCount", resolutionHours.size());
            row.put("averageResolutionHours", avgHours);
            row.put("historyNote", historyNote);
            rows.add(row);
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAiPerformance(LocalDate startDate, LocalDate endDate) {
        DateRange range = resolveDateRange(startDate, endDate);
        List<AiClassificationLog> logs = aiLogRepository.findWithinRange(range.start(), range.end());
        List<ServiceRequest> requests = loadFilteredRequests(range);

        long totalLogs = logs.size();
        long requestLinkedLogs = logs.stream().filter(l -> l.getRequest() != null).count();
        long previewLogs = totalLogs - requestLinkedLogs;
        long availableLogs = logs.stream().filter(AiClassificationLog::isAiAvailable).count();
        long unavailableLogs = totalLogs - availableLogs;
        long lowConfidenceCount = logs.stream()
                .filter(l -> l.isCategoryFallbackUsed()
                        || (l.getCategoryConfidence() != null && l.getCategoryConfidence() < 0.40)
                        || (l.getPriorityConfidence() != null && l.getPriorityConfidence() < 0.40))
                .count();
        long safetyEscalatedLogs = logs.stream().filter(AiClassificationLog::isSafetyEscalated).count();

        long acceptedCount = requests.stream()
                .filter(r -> r.getAiReviewedAt() != null && !r.isAiOverridden())
                .count();
        long overriddenCount = requests.stream()
                .filter(r -> r.getAiReviewedAt() != null && r.isAiOverridden())
                .count();
        long pendingReviewCount = requests.stream()
                .filter(ServiceRequest::isAiRequiresAdminReview)
                .count();

        Map<String, Long> categoryDist = new TreeMap<>();
        Map<String, Long> priorityDist = new LinkedHashMap<>();
        for (String p : List.of("LOW", "MEDIUM", "HIGH", "CRITICAL")) {
            priorityDist.put(p, 0L);
        }
        for (AiClassificationLog log : logs) {
            if (log.getPredictedCategory() != null && !log.getPredictedCategory().isBlank()) {
                categoryDist.merge(log.getPredictedCategory(), 1L, Long::sum);
            }
            if (log.getSuggestedPriority() != null && !log.getSuggestedPriority().isBlank()) {
                priorityDist.merge(log.getSuggestedPriority().toUpperCase(Locale.ROOT), 1L, Long::sum);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("dateRange", range.label());
        result.put("totalClassifications", totalLogs);
        result.put("requestAnalysesPerformed", requestLinkedLogs);
        result.put("previewAnalysesPerformed", previewLogs);
        result.put("availableAnalyses", availableLogs);
        result.put("unavailableAnalyses", unavailableLogs);
        result.put("lowConfidencePredictions", lowConfidenceCount);
        result.put("safetyEscalations", safetyEscalatedLogs);
        result.put("acceptedCount", acceptedCount);
        result.put("overriddenCount", overriddenCount);
        result.put("pendingReviewCount", pendingReviewCount);
        result.put("categoryDistribution", toLabelCountList(categoryDist));
        result.put("priorityDistribution", toLabelCountList(priorityDist));
        result.put("note",
                "Production override counts measure human agreement with suggestions, not formal ML test accuracy. "
                        + "For held-out evaluation metrics, inspect ai-service GET /metrics and GET /priority-metrics.");
        return result;
    }

    private List<Map<String, Object>> aggregateTrends(
            List<ServiceRequest> requests,
            java.util.function.Function<LocalDateTime, String> bucketFn) {
        Map<String, long[]> buckets = new TreeMap<>();
        for (ServiceRequest r : requests) {
            if (r.getCreatedAt() == null) {
                continue;
            }
            String key = bucketFn.apply(r.getCreatedAt());
            long[] arr = buckets.computeIfAbsent(key, k -> new long[3]); // [total, open, completed]
            arr[0]++;
            String status = r.getStatus() != null ? r.getStatus().toUpperCase(Locale.ROOT) : "";
            if ("COMPLETED".equals(status)) {
                arr[2]++;
            } else if (!"CANCELLED".equals(status)) {
                arr[1]++;
            }
        }

        List<Map<String, Object>> list = new ArrayList<>();
        buckets.forEach((period, counts) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("period", period);
            item.put("total", counts[0]);
            item.put("open", counts[1]);
            item.put("completed", counts[2]);
            list.add(item);
        });
        return list;
    }

    private long countStatus(List<ServiceRequest> requests, String target) {
        return requests.stream()
                .filter(r -> target.equalsIgnoreCase(r.getStatus()))
                .count();
    }

    private long countPriority(List<ServiceRequest> requests, String target) {
        return requests.stream()
                .filter(r -> target.equalsIgnoreCase(r.getPriority()))
                .count();
    }

    private List<Map<String, Object>> toLabelCountList(Map<String, Long> map) {
        List<Map<String, Object>> list = new ArrayList<>();
        map.forEach((label, count) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("label", label);
            item.put("count", count);
            list.add(item);
        });
        return list;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
