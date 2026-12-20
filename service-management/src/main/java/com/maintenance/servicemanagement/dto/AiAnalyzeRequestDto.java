package com.maintenance.servicemanagement.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AiAnalyzeRequestDto {

    @NotBlank(message = "Complaint description is required for AI analysis.")
    @Size(max = 1000, message = "Complaint description must be at most 1000 characters.")
    private String description;

    @Size(max = 100)
    private String category;

    @Size(max = 100)
    private String locationType = "Office";

    @Min(value = 0, message = "People affected must be 0 or greater.")
    @Max(value = 100000, message = "People affected must be at most 100000.")
    private Integer peopleAffected = 1;

    private Boolean safetyConcern = false;

    private Boolean essentialServiceInterrupted = false;

    private Boolean recurringIssue = false;

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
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

    public Boolean getSafetyConcern() {
        return safetyConcern;
    }

    public void setSafetyConcern(Boolean safetyConcern) {
        this.safetyConcern = safetyConcern;
    }

    public Boolean getEssentialServiceInterrupted() {
        return essentialServiceInterrupted;
    }

    public void setEssentialServiceInterrupted(Boolean essentialServiceInterrupted) {
        this.essentialServiceInterrupted = essentialServiceInterrupted;
    }

    public Boolean getRecurringIssue() {
        return recurringIssue;
    }

    public void setRecurringIssue(Boolean recurringIssue) {
        this.recurringIssue = recurringIssue;
    }
}
