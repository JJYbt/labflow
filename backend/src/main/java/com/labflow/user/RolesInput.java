package com.labflow.user;

import java.util.List;
import jakarta.validation.constraints.NotEmpty;

public record RolesInput(@NotEmpty List<String> roles, Long labId) {}
