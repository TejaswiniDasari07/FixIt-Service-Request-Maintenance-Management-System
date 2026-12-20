package com.maintenance.servicemanagement.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_classification_logs")
public class AiClassificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id")
    private ServiceRequest request;

    @Column(name = "predicted_category", length = 100)
    private String predictedCategory;

    @Column(name = "category_confidence")
    private Double categoryConfidence;

    @Column(name = "category_fallback_used", nullable = false)
    private boolean categoryFallbackUsed = false;

    @Column(name = "suggested_priority", length = 32)
    private String suggestedPriority;

    @Column(name = "priority_confidence")
    private Double priorityConfidence;

    @Column(name = "safety_escalated", nullable = false)
    private boolean safetyEscalated = false;

    @Column(name = "ai_available", nullable = false)
    private boolean aiAvailable = false;

    @Column(name = "requires_admin_review", nullable = false)
    private boolean requiresAdminReview = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public ServiceRequest getRequest() {
        return request;
    }

    public void setRequest(ServiceRequest request) {
        this.request = request;
    }

    public String getPredictedCategory() {
        return predictedCategory;
    }

    public void setPredictedCategory(String predictedCategory) {
        this.predictedCategory = predictedCategory;
    }

    public Double getCategoryConfidence() {
        return categoryConfidence;
    }

    public void setCategoryConfidence(Double categoryConfidence) {
        this.categoryConfidence = categoryConfidence;
    }

    public boolean isCategoryFallbackUsed() {
        return categoryFallbackUsed;
    }

    public void setCategoryFallbackUsed(boolean categoryFallbackUsed) {
        this.categoryFallbackUsed = categoryFallbackUsed;
    }

    public String getSuggestedPriority() {
        return suggestedPriority;
    }

    public void setSuggestedPriority(String suggestedPriority) {
        this.suggestedPriority = suggestedPriority;
    }

    public Double getPriorityConfidence() {
        return priorityConfidence;
    }

    public void setPriorityConfidence(Double priorityConfidence) {
        this.priorityConfidence = priorityConfidence;
    }

    public boolean isSafetyEscalated() {
        return safetyEscalated;
    }

    public void setSafetyEscalated(boolean safetyEscalated) {
        this.safetyEscalated = safetyEscalated;
    }

    public boolean isAiAvailable() {
        return aiAvailable;
    }

    public void setAiAvailable(boolean aiAvailable) {
        this.aiAvailable = aiAvailable;
    }

    public boolean isRequiresAdminReview() {
        return requiresAdminReview;
    }

    public void setRequiresAdminReview(boolean requiresAdminReview) {
        this.requiresAdminReview = requiresAdminReview;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
