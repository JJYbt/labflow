package com.labflow.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class RequestModels {
    private RequestModels() {}

    public record Login(
        @NotBlank @Size(max = 40) String username,
        @NotBlank @Size(max = 100) String password
    ) {}

    public record Demo(@NotBlank String username) {}


    public record DeviceInput(
        @NotBlank @Size(max = 30) String code,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 100) String model,
        @Positive long categoryId,
        @Positive long labId,
        @NotNull @Size(max = 1000) String description,
        Long imageId,
        List<Long> tagIds
    ) {}

    public record ReservationInput(
        @Positive long deviceId,
        @NotNull LocalDateTime startAt,
        @NotNull LocalDateTime endAt,
        @NotBlank @Size(max = 300) String purpose
    ) {}

    public record ActionInput(
        @NotBlank String action,
        @Size(max = 1000) String note,
        String condition,
        List<Map<String, Object>> checks
    ) {}


    public record MaintenanceInput(
        @Positive long deviceId,
        @NotBlank @Size(max = 40) String faultType,
        @NotBlank @Size(max = 1000) String description
    ) {}


    public record RolesInput(@NotEmpty List<String> roles, Long labId) {}

    public record UserInput(
        @NotBlank @Size(max = 40) String username,
        @NotBlank @Size(max = 50) String name,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotEmpty List<String> roles,
        Long labId
    ) {}
}
