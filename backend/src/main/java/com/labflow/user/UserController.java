package com.labflow.user;

import com.labflow.auth.Auth;
import java.util.Map;
import org.springframework.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class UserController {
    private final Auth auth;
    private final UserService users;

    public UserController(Auth auth, UserService users) {
        this.auth = auth;
        this.users = users;
    }

    @GetMapping("/users")
    Object list(HttpServletRequest request) {
        return users.users(auth.user(request));
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    Auth.User create(@Valid @RequestBody UserInput input, HttpServletRequest request) {
        return users.createUser(input, auth.user(request));
    }

    @PutMapping("/users/{id}/roles")
    Object roles(@PathVariable long id, @Valid @RequestBody RolesInput input, HttpServletRequest request) {
        users.roles(id, input, auth.user(request));
        return Map.of("ok", true);
    }
}
