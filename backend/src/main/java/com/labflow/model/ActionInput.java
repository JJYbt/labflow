package com.labflow.model;

import java.util.List;
import java.util.Map;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ActionInput(
    @NotBlank String action,
    @Size(max = 1000) String note,
    String condition,
    List<Map<String, Object>> checks
) {}
