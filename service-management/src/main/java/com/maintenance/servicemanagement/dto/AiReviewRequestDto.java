package com.maintenance.servicemanagement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class AiReviewRequestDto {

    @NotBlank(message = "Confirmed category is required.")
    @Size(max = 100, message = "Category must be at most 100 characters.")
    private String confirmedCategory;

    @NotBlank(message = "Confirmed priority is required.")
    @Pattern(
            regexp = "(?i)^(LOW|MEDIUM|HIGH|CRITICAL)$",
            message = "Priority must be LOW, MEDIUM, HIGH, or CRITICAL."
    )
    private String confirmedPriority;

    @Size(max = 500, message = "Override reason must be at most 500 characters.")
    private String overrideReason;

    public String getConfirmedCategory() {
        return confirmedCategory;
    }

    public void setConfirmedCategory(String confirmedCategory) {
        this.confirmedCategory = confirmedCategory;
    }

    public String getConfirmedPriority() {
        return confirmedPriority;
    }

    public void setConfirmedPriority(String confirmedPriority) {
        this.confirmedPriority = confirmedPriority;
    }

    public String getOverrideReason() {
        return overrideReason;
    }

    public void setOverrideReason(String overrideReason) {
        this.overrideReason = overrideReason;
    }
}
