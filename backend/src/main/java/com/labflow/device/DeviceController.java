package com.labflow.device;

import com.labflow.auth.Auth;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DeviceController {
    private final Auth auth;
    private final DeviceService devices;

    public DeviceController(Auth auth, DeviceService devices) {
        this.auth = auth;
        this.devices = devices;
    }

    @GetMapping("/references")
    Object references(HttpServletRequest request) {
        auth.user(request);
        return devices.references();
    }

    @GetMapping("/devices")
    Object list(HttpServletRequest request,
                @RequestParam(defaultValue = "") String search,
                @RequestParam(required = false) Long category,
                @RequestParam(defaultValue = "ALL") String status,
                @RequestParam(defaultValue = "0") int page,
                @RequestParam(defaultValue = "6") int size) {
        auth.user(request);
        return devices.devices(search, category, status, page, size);
    }

    @GetMapping("/devices/{id}")
    Object detail(@PathVariable long id, HttpServletRequest request) {
        auth.user(request);
        return devices.deviceDetail(id);
    }

    @PostMapping("/devices")
    Object create(@Valid @RequestBody DeviceInput input, HttpServletRequest request) {
        return devices.saveDevice(null, input, auth.user(request));
    }

    @PutMapping("/devices/{id}")
    Object update(@PathVariable long id, @Valid @RequestBody DeviceInput input, HttpServletRequest request) {
        return devices.saveDevice(id, input, auth.user(request));
    }
}
