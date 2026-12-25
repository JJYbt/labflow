package com.labflow.catalog;

import com.labflow.auth.Auth;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final Auth auth;
    private final CatalogService catalog;

    public CatalogController(Auth auth, CatalogService catalog) {
        this.auth = auth;
        this.catalog = catalog;
    }

    record Laboratory(@NotBlank @Size(max=80) String name, @NotBlank @Size(max=100) String location) {}
    record Category(@NotBlank @Size(max=50) String name) {}

    @PostMapping("/laboratories")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> createLab(@Valid @RequestBody Laboratory input, HttpServletRequest request) {
        return catalog.addLab(auth.user(request), input.name().strip(), input.location().strip());
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> createCategory(@Valid @RequestBody Category input, HttpServletRequest request) {
        return catalog.addCategory(auth.user(request), input.name().strip());
    }
}
