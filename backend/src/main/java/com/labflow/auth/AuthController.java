package com.labflow.auth;

import com.labflow.error.ApiException;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final Auth auth;
    private final boolean demoEnabled;

    public AuthController(Auth auth, @Value("${app.demo}") boolean demoEnabled) {
        this.auth = auth;
        this.demoEnabled = demoEnabled;
    }

    @PostMapping("/auth/login")
    Object login(@Valid @RequestBody Login body) {
        return auth.login(body.username(), body.password());
    }

    @PostMapping("/auth/demo")
    Object demo(@Valid @RequestBody Demo body) {
        if (!demoEnabled) throw new ApiException(403, "快捷体验已关闭");
        if (!Set.of("admin", "manager", "student", "manager2", "manager3", "manager4", "manager5").contains(body.username())) {
            throw new ApiException(400, "无效的体验账号");
        }
        return auth.login(body.username(), "Labflow123!");
    }

    @PostMapping("/auth/logout")
    Object logout(HttpServletRequest request) {
        auth.logout(request);
        return Map.of("ok", true);
    }

    @GetMapping("/me")
    Auth.User me(HttpServletRequest request) {
        return auth.user(request);
    }
}
