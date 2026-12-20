package com.maintenance.servicemanagement.dto;

import com.maintenance.servicemanagement.entity.Role;
import jakarta.validation.constraints.Size;

public class AdminUpdateUserDto {

    @Size(max = 255)
    private String fullName;

    @Size(max = 30)
    private String phone;

    private Role role;

    private Boolean enabled;

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }
}
