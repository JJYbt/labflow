package com.labflow.report;

import com.labflow.auth.Auth;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ReportController {
    private final Auth auth;
    private final Reports reports;

    public ReportController(Auth auth, Reports reports) {
        this.auth = auth;
        this.reports = reports;
    }

    @GetMapping("/reports/{id}")
    Object read(@PathVariable String id, HttpServletRequest request) {
        return reports.read(id, auth.user(request));
    }
}
