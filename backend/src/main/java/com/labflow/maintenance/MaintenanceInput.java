package com.labflow.maintenance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record MaintenanceInput(
    @Positive long deviceId,
    @NotBlank @Size(max = 40) String faultType,
    @NotBlank @Size(max = 1000) String description
) {}
