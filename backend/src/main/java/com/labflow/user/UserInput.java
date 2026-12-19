package com.labflow.user;

import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record UserInput(
    @NotBlank @Size(max = 40) String username,
    @NotBlank @Size(max = 50) String name,
    @NotBlank @Size(min = 8, max = 72) String password,
    @NotEmpty List<String> roles,
    Long labId
) {}
