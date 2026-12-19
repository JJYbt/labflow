package com.labflow.overview;

import com.labflow.auth.Auth;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DashboardController {
    private final Auth auth;
    private final DashboardService dashboard;

    public DashboardController(Auth auth, DashboardService dashboard) {
        this.auth = auth;
        this.dashboard = dashboard;
    }

    @GetMapping("/dashboard")
    Object read(HttpServletRequest request) {
        return dashboard.dashboard(auth.user(request));
    }
}
