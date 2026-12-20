package com.maintenance.servicemanagement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ServiceRequestInputDto {

    @NotBlank(message = "Issue title is required.")
    @Size(max = 255, message = "Issue title must be at most 255 characters.")
    private String title;

    @NotBlank(message = "Description is required.")
    @Size(max = 1000, message = "Description must be at most 1000 characters.")
    private String description;

    @NotBlank(message = "Location is required.")
    @Size(max = 255, message = "Location must be at most 255 characters.")
    private String location;

    @Pattern(
            regexp = "(?i)^(HIGH|MEDIUM|LOW)$",
            message = "Priority must be HIGH, MEDIUM, or LOW."
    )
    private String priority;

    @Pattern(
            regexp = "(?i)^(PENDING|IN_PROGRESS|COMPLETED|CANCELLED)$",
            message = "Status must be PENDING, IN_PROGRESS, COMPLETED, or CANCELLED."
    )
    private String status;

    @Size(max = 2000, message = "Maintenance notes must be at most 2000 characters.")
    private String maintenanceNotes;

    /** Optional technician ID for atomic assign/reassign during create or update. */
    private Long technicianId;

    /** Set true on update to explicitly clear an existing technician assignment. */
    private Boolean unassignTechnician;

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

    public Long getTechnicianId() {
        return technicianId;
    }

    public void setTechnicianId(Long technicianId) {
        this.technicianId = technicianId;
    }

    public Boolean getUnassignTechnician() {
        return unassignTechnician;
    }

    public void setUnassignTechnician(Boolean unassignTechnician) {
        this.unassignTechnician = unassignTechnician;
    }

    public String getMaintenanceNotes() {
        return maintenanceNotes;
    }

    public void setMaintenanceNotes(String maintenanceNotes) {
        this.maintenanceNotes = maintenanceNotes;
    }
}
