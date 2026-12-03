package com.labflow;

import java.time.LocalDateTime;
import java.util.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class Api {
    public record Login(@NotBlank @Size(max=40) String username,@NotBlank @Size(max=100) String password) {}
    public record Demo(@NotBlank String username) {}
    public record DeviceInput(@NotBlank @Size(max=30) String code,@NotBlank @Size(max=100) String name,@NotBlank @Size(max=100) String model,@Positive long categoryId,@Positive long labId,@NotNull @Size(max=1000) String description,Long imageId,List<Long> tagIds) {}
    public record ReservationInput(@Positive long deviceId,@NotNull LocalDateTime startAt,@NotNull LocalDateTime endAt,@NotBlank @Size(max=300) String purpose) {}
    public record ActionInput(@NotBlank String action,@Size(max=1000) String note,String condition,List<Map<String,Object>> checks) {}
    public record MaintenanceInput(@Positive long deviceId,@NotBlank @Size(max=40) String faultType,@NotBlank @Size(max=1000) String description) {}
    public record RolesInput(@NotEmpty List<String> roles,Long labId) {}
    private final Auth auth;private final LabService service;private final Uploads uploads;private final Reports reports;
    @Value("${app.demo}") boolean demo;
    @Value("${app.db-kind}") String dbKind;
    public Api(Auth auth,LabService service,Uploads uploads,Reports reports) {this.auth=auth;this.service=service;this.uploads=uploads;this.reports=reports;}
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
    @PostMapping("/reservations/{id}/actions") Object reservationAction(@PathVariable long id,@Valid @RequestBody ActionInput body,HttpServletRequest r) {return service.reservationAction(id,body,auth.user(r));}
    @GetMapping("/loans") Object loans(HttpServletRequest r) {return service.loans(auth.user(r));}
    @GetMapping("/maintenance") Object maintenance(HttpServletRequest r) {return service.maintenance(auth.user(r));}
    @PostMapping("/maintenance") Object maintenance(@Valid @RequestBody MaintenanceInput body,HttpServletRequest r) {return service.createMaintenance(body,auth.user(r));}
    @PostMapping("/maintenance/{id}/actions") Object maintenanceAction(@PathVariable long id,@Valid @RequestBody ActionInput body,HttpServletRequest r) {return service.maintenanceAction(id,body,auth.user(r));}
    @GetMapping("/reports/{id}") Object report(@PathVariable String id,HttpServletRequest r) {return reports.read(id,auth.user(r));}
    @GetMapping("/stats") Object stats(HttpServletRequest r) {return service.stats(auth.user(r));}
    @GetMapping("/users") Object users(HttpServletRequest r) {return service.users(auth.user(r));}
    @PutMapping("/users/{id}/roles") Object roles(@PathVariable long id,@Valid @RequestBody RolesInput body,HttpServletRequest r) {service.roles(id,body,auth.user(r));return Map.of("ok",true);}
    @PostMapping("/uploads") Object upload(@RequestParam MultipartFile file,HttpServletRequest r) throws Exception {return uploads.save(file,auth.user(r));}
}
