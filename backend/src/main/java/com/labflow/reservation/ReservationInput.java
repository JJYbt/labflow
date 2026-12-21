package com.labflow.reservation;

import java.time.LocalDateTime;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ReservationInput(
    @Positive long deviceId,
    @NotNull LocalDateTime startAt,
    @NotNull LocalDateTime endAt,
    @NotBlank @Size(max = 300) String purpose
) {}
