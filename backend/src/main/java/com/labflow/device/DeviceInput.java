package com.labflow.device;

import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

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
