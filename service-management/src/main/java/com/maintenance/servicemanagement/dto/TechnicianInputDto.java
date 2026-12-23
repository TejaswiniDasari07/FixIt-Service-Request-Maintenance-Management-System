package com.maintenance.servicemanagement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class TechnicianInputDto {

    @NotBlank(message = "Technician name is required.")
    @Size(max = 255, message = "Technician name must be at most 255 characters.")
    private String name;

    @NotBlank(message = "Email address is required.")
    @Email(message = "Please provide a valid email address.")
    @Size(max = 255, message = "Email address must be at most 255 characters.")
    private String email;

    @NotBlank(message = "Phone number is required.")
    @Size(max = 30, message = "Phone number must be at most 30 characters.")
    private String phone;

    @NotBlank(message = "Specialization is required.")
    @Size(max = 255, message = "Specialization must be at most 255 characters.")
    private String specialization;

    @Size(max = 120, message = "Role title must be at most 120 characters.")
    private String roleTitle;

    @Size(max = 500, message = "Skills description must be at most 500 characters.")
    private String skills;

    @Min(value = 0, message = "Experience years must be 0 or greater.")
    @Max(value = 60, message = "Experience years must be at most 60.")
    private Integer experienceYears;

    @Pattern(
            regexp = "(?i)^(AVAILABLE|BUSY|UNAVAILABLE)$",
            message = "Availability must be AVAILABLE, BUSY, or UNAVAILABLE."
    )
    private String availability;

    /**
     * Optional initial password for creating a linked TECHNICIAN login account
     * atomically when an admin adds a new technician.
     */
    @Size(min = 8, max = 72, message = "Initial password must be between 8 and 72 characters.")
    private String initialPassword;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public String getAvailability() {
        return availability;
    }

    public void setAvailability(String availability) {
        this.availability = availability;
    }

    public String getInitialPassword() {
        return initialPassword;
    }

    public void setInitialPassword(String initialPassword) {
        this.initialPassword = initialPassword;
    }

    public String getRoleTitle() {
        return roleTitle;
    }

    public void setRoleTitle(String roleTitle) {
        this.roleTitle = roleTitle;
    }

    public String getSkills() {
        return skills;
    }

    public void setSkills(String skills) {
        this.skills = skills;
    }

    public Integer getExperienceYears() {
        return experienceYears;
    }

    public void setExperienceYears(Integer experienceYears) {
        this.experienceYears = experienceYears;
    }
}
