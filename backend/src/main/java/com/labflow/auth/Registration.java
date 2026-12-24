package com.labflow.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record Registration(
    @NotBlank @Size(max = 40) String username,
    @NotBlank @Size(max = 50) String name,
    @NotBlank @Size(min = 8, max = 72) String password
) {}
