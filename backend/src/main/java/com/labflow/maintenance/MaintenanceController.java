package com.labflow.maintenance;

import com.labflow.auth.Auth;
import com.labflow.model.ActionInput;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class MaintenanceController {
    private final Auth auth;
    private final MaintenanceService maintenance;

    public MaintenanceController(Auth auth, MaintenanceService maintenance) {
        this.auth = auth;
        this.maintenance = maintenance;
    }

    @GetMapping("/maintenance")
    Object list(HttpServletRequest request) {
        return maintenance.maintenance(auth.user(request));
    }

    @PostMapping("/maintenance")
    Object create(@Valid @RequestBody MaintenanceInput input, HttpServletRequest request) {
        return maintenance.createMaintenance(input, auth.user(request));
    }

    @PostMapping("/maintenance/{id}/actions")
    Object apply(@PathVariable long id, @Valid @RequestBody ActionInput input, HttpServletRequest request) {
        return maintenance.maintenanceAction(id, input, auth.user(request));
    }
}
