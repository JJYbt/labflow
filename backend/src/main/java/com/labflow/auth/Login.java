package com.labflow.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record Login(
    @NotBlank @Size(max = 40) String username,
    @NotBlank @Size(max = 100) String password
) {}
