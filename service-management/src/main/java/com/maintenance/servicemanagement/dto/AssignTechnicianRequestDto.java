package com.maintenance.servicemanagement.dto;

import jakarta.validation.constraints.Size;

public class AssignTechnicianRequestDto {

    private Boolean overrideUnavailable = false;

    @Size(max = 500, message = "Override reason must be at most 500 characters.")
    private String overrideReason;

    public Boolean getOverrideUnavailable() {
        return overrideUnavailable;
    }

    public void setOverrideUnavailable(Boolean overrideUnavailable) {
        this.overrideUnavailable = overrideUnavailable;
    }

    public String getOverrideReason() {
        return overrideReason;
    }

    public void setOverrideReason(String overrideReason) {
        this.overrideReason = overrideReason;
    }
}
