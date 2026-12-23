
package com.maintenance.servicemanagement.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "service_requests")
public class ServiceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 1000)
    private String description;

    private String location;

    private String priority;

    private String status = "PENDING";

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Column(name = "maintenance_notes", length = 2000)
    private String maintenanceNotes;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdBy;

    // Structured complaint context for AI priority prediction
    @Column(name = "location_type", length = 100)
    private String locationType;

    @Column(name = "people_affected")
    private Integer peopleAffected;

    @Column(name = "safety_concern", nullable = false)
    private boolean safetyConcern = false;

    @Column(name = "essential_service_interrupted", nullable = false)
    private boolean essentialServiceInterrupted = false;

    @Column(name = "recurring_issue", nullable = false)
    private boolean recurringIssue = false;

    // Final confirmed category + immutable AI suggestion audit fields
    @Column(name = "category", length = 100)
    private String category;

    @Column(name = "predicted_category", length = 100)
    private String predictedCategory;

    @Column(name = "category_confidence")
    private Double categoryConfidence;

    @Column(name = "category_model_name", length = 150)
    private String categoryModelName;

    @Column(name = "category_source", length = 64)
    private String categorySource;

    @Column(name = "suggested_priority", length = 32)
    private String suggestedPriority;

    @Column(name = "priority_confidence")
    private Double priorityConfidence;

    @Column(name = "priority_model_name", length = 150)
    private String priorityModelName;

    @Column(name = "priority_source", length = 64)
    private String prioritySource;

    @Column(name = "ai_reason", length = 2000)
    private String aiReason;

    @Column(name = "ai_emergency_guidance", length = 1000)
    private String aiEmergencyGuidance;

    @Column(name = "ai_safety_escalated", nullable = false)
    private boolean aiSafetyEscalated = false;

    @Column(name = "ai_requires_admin_review", nullable = false)
    private boolean aiRequiresAdminReview = false;

    @Column(name = "ai_available", nullable = false)
    private boolean aiAvailable = false;

    @Column(name = "ai_error_message", length = 500)
    private String aiErrorMessage;

    @Column(name = "ai_overridden", nullable = false)
    private boolean aiOverridden = false;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ai_reviewed_by_user_id")
    private User aiReviewedBy;

    @Column(name = "ai_reviewed_at")
    private LocalDateTime aiReviewedAt;

    @Column(name = "assignment_override_reason", length = 500)
    private String assignmentOverrideReason;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "auto_assigned", nullable = false)
    private boolean autoAssigned = false;

    @Column(name = "assignment_reason", length = 1000)
    private String assignmentReason;

    @Column(name = "assignment_score")
    private Double assignmentScore;

    @Column(name = "needs_manual_assignment", nullable = false)
    private boolean needsManualAssignment = false;

    @Column(name = "emergency_attention_required", nullable = false)
    private boolean emergencyAttentionRequired = false;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    // Technician Assignment
    @ManyToOne
    @JoinColumn(name = "technician_id")
    private Technician technician;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // Getters and Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // Technician Getter and Setter

    public Technician getTechnician() {
        return technician;
    }

    public void setTechnician(Technician technician) {
        this.technician = technician;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getMaintenanceNotes() {
        return maintenanceNotes;
    }

    public void setMaintenanceNotes(String maintenanceNotes) {
        this.maintenanceNotes = maintenanceNotes;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public Long getCreatedByUserId() {
        return createdBy != null ? createdBy.getId() : null;
    }

    public String getCreatedByName() {
        return createdBy != null ? createdBy.getFullName() : null;
    }

    public String getCreatedByEmail() {
        return createdBy != null ? createdBy.getEmail() : null;
    }

    public String getLocationType() {
        return locationType;
    }

    public void setLocationType(String locationType) {
        this.locationType = locationType;
    }

    public Integer getPeopleAffected() {
        return peopleAffected;
    }

    public void setPeopleAffected(Integer peopleAffected) {
        this.peopleAffected = peopleAffected;
    }

    public boolean isSafetyConcern() {
        return safetyConcern;
    }

    public void setSafetyConcern(boolean safetyConcern) {
        this.safetyConcern = safetyConcern;
    }

    public boolean isEssentialServiceInterrupted() {
        return essentialServiceInterrupted;
    }

    public void setEssentialServiceInterrupted(boolean essentialServiceInterrupted) {
        this.essentialServiceInterrupted = essentialServiceInterrupted;
    }

    public boolean isRecurringIssue() {
        return recurringIssue;
    }

    public void setRecurringIssue(boolean recurringIssue) {
        this.recurringIssue = recurringIssue;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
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

    public String getCategoryModelName() {
        return categoryModelName;
    }

    public void setCategoryModelName(String categoryModelName) {
        this.categoryModelName = categoryModelName;
    }

    public String getCategorySource() {
        return categorySource;
    }

    public void setCategorySource(String categorySource) {
        this.categorySource = categorySource;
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

    public String getPriorityModelName() {
        return priorityModelName;
    }

    public void setPriorityModelName(String priorityModelName) {
        this.priorityModelName = priorityModelName;
    }

    public String getPrioritySource() {
        return prioritySource;
    }

    public void setPrioritySource(String prioritySource) {
        this.prioritySource = prioritySource;
    }

    public String getAiReason() {
        return aiReason;
    }

    public void setAiReason(String aiReason) {
        this.aiReason = aiReason;
    }

    public String getAiEmergencyGuidance() {
        return aiEmergencyGuidance;
    }

    public void setAiEmergencyGuidance(String aiEmergencyGuidance) {
        this.aiEmergencyGuidance = aiEmergencyGuidance;
    }

    public boolean isAiSafetyEscalated() {
        return aiSafetyEscalated;
    }

    public void setAiSafetyEscalated(boolean aiSafetyEscalated) {
        this.aiSafetyEscalated = aiSafetyEscalated;
    }

    public boolean isAiRequiresAdminReview() {
        return aiRequiresAdminReview;
    }

    public void setAiRequiresAdminReview(boolean aiRequiresAdminReview) {
        this.aiRequiresAdminReview = aiRequiresAdminReview;
    }

    public boolean isAiAvailable() {
        return aiAvailable;
    }

    public void setAiAvailable(boolean aiAvailable) {
        this.aiAvailable = aiAvailable;
    }

    public String getAiErrorMessage() {
        return aiErrorMessage;
    }

    public void setAiErrorMessage(String aiErrorMessage) {
        this.aiErrorMessage = aiErrorMessage;
    }

    public boolean isAiOverridden() {
        return aiOverridden;
    }

    public void setAiOverridden(boolean aiOverridden) {
        this.aiOverridden = aiOverridden;
    }

    public User getAiReviewedBy() {
        return aiReviewedBy;
    }

    public void setAiReviewedBy(User aiReviewedBy) {
        this.aiReviewedBy = aiReviewedBy;
    }

    public LocalDateTime getAiReviewedAt() {
        return aiReviewedAt;
    }

    public void setAiReviewedAt(LocalDateTime aiReviewedAt) {
        this.aiReviewedAt = aiReviewedAt;
    }

    public String getAiReviewedByName() {
        return aiReviewedBy != null ? aiReviewedBy.getFullName() : null;
    }

    public String getAiReviewedByEmail() {
        return aiReviewedBy != null ? aiReviewedBy.getEmail() : null;
    }

    public String getAssignmentOverrideReason() {
        return assignmentOverrideReason;
    }

    public void setAssignmentOverrideReason(String assignmentOverrideReason) {
        this.assignmentOverrideReason = assignmentOverrideReason;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public void setAssignedAt(LocalDateTime assignedAt) {
        this.assignedAt = assignedAt;
    }

    public boolean isAutoAssigned() {
        return autoAssigned;
    }

    public void setAutoAssigned(boolean autoAssigned) {
        this.autoAssigned = autoAssigned;
    }

    public String getAssignmentReason() {
        return assignmentReason;
    }

    public void setAssignmentReason(String assignmentReason) {
        this.assignmentReason = assignmentReason;
    }

    public Double getAssignmentScore() {
        return assignmentScore;
    }

    public void setAssignmentScore(Double assignmentScore) {
        this.assignmentScore = assignmentScore;
    }

    public boolean isNeedsManualAssignment() {
        return needsManualAssignment;
    }

    public void setNeedsManualAssignment(boolean needsManualAssignment) {
        this.needsManualAssignment = needsManualAssignment;
    }

    public boolean isEmergencyAttentionRequired() {
        return emergencyAttentionRequired;
    }

    public void setEmergencyAttentionRequired(boolean emergencyAttentionRequired) {
        this.emergencyAttentionRequired = emergencyAttentionRequired;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }
}
