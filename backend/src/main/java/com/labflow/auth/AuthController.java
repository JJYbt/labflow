package com.labflow.auth;

import com.labflow.user.UserService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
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
    private final UserService users;

    public AuthController(Auth auth, UserService users) {
        this.auth = auth;
        this.users = users;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    Auth.User register(@Valid @RequestBody Registration body) {
        return users.registerStudent(body);
    }

    @PostMapping("/auth/login")
    Object login(@Valid @RequestBody Login body) {
        return auth.login(body.username(), body.password());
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
