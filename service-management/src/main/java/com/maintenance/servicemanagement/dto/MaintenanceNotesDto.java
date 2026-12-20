package com.maintenance.servicemanagement.dto;

import jakarta.validation.constraints.Size;

public class MaintenanceNotesDto {

    @Size(max = 2000, message = "Maintenance notes must be at most 2000 characters.")
    private String maintenanceNotes;

    public String getMaintenanceNotes() {
        return maintenanceNotes;
    }

    public void setMaintenanceNotes(String maintenanceNotes) {
        this.maintenanceNotes = maintenanceNotes;
    }
}
