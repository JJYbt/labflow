package com.labflow.api;

import com.labflow.auth.Auth;
import com.labflow.error.ApiException;
import com.labflow.model.RequestModels.*;
import com.labflow.report.Reports;
import com.labflow.service.LabService;
import com.labflow.service.ReservationPlanning;
import com.labflow.upload.Uploads;

import java.time.LocalDateTime;
import java.util.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class Api {
    private final Auth auth;private final LabService service;private final Uploads uploads;private final Reports reports;
    private final ReservationPlanning planning;
    @Value("${app.demo}") boolean demo;
    @Value("${app.db-kind}") String dbKind;
    public Api(Auth auth,LabService service,Uploads uploads,Reports reports,ReservationPlanning planning) {this.auth=auth;this.service=service;this.uploads=uploads;this.reports=reports;this.planning=planning;}
    @GetMapping("/meta") Object meta() {return Map.of("name","LabFlow","version","1.0.0","demo",demo,"database",dbKind,"reports",reports.mode);}
    @PostMapping("/auth/login") Object login(@Valid @RequestBody Login body) {return auth.login(body.username(),body.password());}
    @PostMapping("/auth/demo") Object demo(@Valid @RequestBody Demo body) {if(!demo) throw new ApiException(403,"快捷体验已关闭");if(!Set.of("admin","manager","student").contains(body.username())) throw new ApiException(400,"无效的体验账号");return auth.login(body.username(),"Labflow123!");}
    @PostMapping("/auth/logout") Object logout(HttpServletRequest r) {auth.logout(r);return Map.of("ok",true);}
    @GetMapping("/me") Object me(HttpServletRequest r) {return auth.user(r);}
    @GetMapping("/references") Object references(HttpServletRequest r) {auth.user(r);return service.references();}
    @GetMapping("/devices") Object devices(HttpServletRequest r,@RequestParam(defaultValue="") String search,@RequestParam(required=false) Long category,@RequestParam(defaultValue="ALL") String status,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="6") int size) {auth.user(r);return service.devices(search,category,status,page,size);}
    @GetMapping("/devices/{id}") Object device(@PathVariable long id,HttpServletRequest r) {return service.deviceDetail(id,auth.user(r));}
    @PostMapping("/devices") Object create(@Valid @RequestBody DeviceInput body,HttpServletRequest r) {return service.saveDevice(null,body,auth.user(r));}
    @PutMapping("/devices/{id}") Object update(@PathVariable long id,@Valid @RequestBody DeviceInput body,HttpServletRequest r) {return service.saveDevice(id,body,auth.user(r));}
    @GetMapping("/dashboard") Object dashboard(HttpServletRequest r) {return service.dashboard(auth.user(r));}
    @GetMapping("/reservations") Object reservations(HttpServletRequest r,@RequestParam(defaultValue="ALL") String status,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="8") int size,@RequestParam(required=false) Long deviceId) {return service.reservations(auth.user(r),status,page,size,deviceId);}
    @PostMapping("/reservations") Object reserve(@Valid @RequestBody ReservationInput body,HttpServletRequest r) {return service.reserve(body,auth.user(r));}
    @GetMapping("/devices/{id}/availability")
    ReservationPlanning.Availability availability(
        @PathVariable long id,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime windowStart,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime windowEnd,
        @RequestParam int durationMinutes, HttpServletRequest request) {
        auth.user(request);
        return planning.availability(id,windowStart,windowEnd,durationMinutes);
    }
    @PostMapping("/reservation-proposals")
    ReservationPlanning.Proposal propose(@Valid @RequestBody ReservationInput body,HttpServletRequest request) {
        return planning.propose(body,auth.user(request));
    }
    @PostMapping("/reservation-proposals/{id}/confirm")
    ReservationPlanning.Confirmation confirm(@PathVariable UUID id,HttpServletRequest request) {
        return planning.confirm(id,auth.user(request));
    }
    @PostMapping("/reservations/{id}/actions") Object reservationAction(@PathVariable long id,@Valid @RequestBody ActionInput body,HttpServletRequest r) {return service.reservationAction(id,body,auth.user(r));}
    @GetMapping("/loans") Object loans(HttpServletRequest r) {return service.loans(auth.user(r));}
    @GetMapping("/maintenance") Object maintenance(HttpServletRequest r) {return service.maintenance(auth.user(r));}
    @PostMapping("/maintenance") Object maintenance(@Valid @RequestBody MaintenanceInput body,HttpServletRequest r) {return service.createMaintenance(body,auth.user(r));}
    @PostMapping("/maintenance/{id}/actions") Object maintenanceAction(@PathVariable long id,@Valid @RequestBody ActionInput body,HttpServletRequest r) {return service.maintenanceAction(id,body,auth.user(r));}
    @GetMapping("/reports/{id}") Object report(@PathVariable String id,HttpServletRequest r) {return reports.read(id,auth.user(r));}
    @GetMapping("/stats") Object stats(HttpServletRequest r) {return service.stats(auth.user(r));}
    @GetMapping("/users") Object users(HttpServletRequest r) {return service.users(auth.user(r));}
    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    Auth.User createUser(@Valid @RequestBody UserInput body, HttpServletRequest request) {
        return service.createUser(body, auth.user(request));
    }
    @PutMapping("/users/{id}/roles") Object roles(@PathVariable long id,@Valid @RequestBody RolesInput body,HttpServletRequest r) {service.roles(id,body,auth.user(r));return Map.of("ok",true);}
    @PostMapping("/uploads") Object upload(@RequestParam MultipartFile file,HttpServletRequest r) throws Exception {return uploads.save(file,auth.user(r));}
}
