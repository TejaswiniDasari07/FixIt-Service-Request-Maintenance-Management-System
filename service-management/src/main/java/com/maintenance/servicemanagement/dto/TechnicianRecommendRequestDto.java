package com.maintenance.servicemanagement.dto;

import jakarta.validation.constraints.NotNull;

public class TechnicianRecommendRequestDto {

    @NotNull(message = "requestId is required.")
    private Long requestId;

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }
}
