package com.labflow.statistics;

import com.labflow.auth.Auth;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class StatisticsController {
    private final Auth auth;
    private final StatisticsService statistics;

    public StatisticsController(Auth auth, StatisticsService statistics) {
        this.auth = auth;
        this.statistics = statistics;
    }

    @GetMapping("/stats/month")
    Object month(@org.springframework.web.bind.annotation.RequestParam String month, HttpServletRequest request) {
        try {
            return statistics.month(auth.user(request), java.time.YearMonth.parse(month));
        } catch (java.time.DateTimeException invalid) {
            throw new com.labflow.error.ApiException(400,"月份格式应为 yyyy-MM");
        }
    }

    @GetMapping("/stats")
    Object read(HttpServletRequest request) {
        return statistics.stats(auth.user(request));
    }
}
