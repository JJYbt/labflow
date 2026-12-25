package com.labflow.reservation;

import com.labflow.auth.Auth;
import com.labflow.model.ActionInput;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ReservationController {
    private final Auth auth;
    private final ReservationService reservations;
    private final ReservationPlanning planning;
    private final ReservationActions actions;

    public ReservationController(Auth auth, ReservationService reservations, ReservationPlanning planning, ReservationActions actions) {
        this.auth = auth;
        this.reservations = reservations;
        this.planning = planning;
        this.actions = actions;
    }

    @GetMapping("/reservations")
    Object list(HttpServletRequest request,
                @RequestParam(defaultValue = "ALL") String status,
                @RequestParam(defaultValue = "0") int page,
                @RequestParam(defaultValue = "8") int size,
                @RequestParam(required = false) Long deviceId) {
        return reservations.reservations(auth.user(request), status, page, size, deviceId);
    }

    public record DueChange(@jakarta.validation.constraints.NotNull LocalDateTime dueAt) {}

    @PostMapping("/reservations/{id}/due")
    Object changeDue(@PathVariable long id, @Valid @RequestBody DueChange input, HttpServletRequest request) {
        return reservations.changeDue(id, input.dueAt(), auth.user(request));
    }

    @PostMapping("/reservations/{id}/reschedule")
    Object reschedule(@PathVariable long id, @Valid @RequestBody ReservationInput input, HttpServletRequest request) {
        return reservations.reschedule(id,input,auth.user(request));
    }

    @PostMapping("/reservations")
    Object reserve(@Valid @RequestBody ReservationInput input, HttpServletRequest request) {
        return reservations.reserve(input, auth.user(request));
    }

    @GetMapping("/devices/{id}/availability")
    ReservationPlanning.Availability availability(
        @PathVariable long id,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime windowStart,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime windowEnd,
        @RequestParam int durationMinutes,
        @RequestParam(required = false) Long rescheduleId,
        HttpServletRequest request
    ) {
        return planning.availability(id, windowStart, windowEnd, durationMinutes, auth.user(request), rescheduleId);
    }

    @PostMapping("/reservation-proposals")
    ReservationPlanning.Proposal propose(@Valid @RequestBody ReservationInput input, HttpServletRequest request) {
        return planning.propose(input, auth.user(request));
    }

    @PostMapping("/reservation-proposals/{id}/confirm")
    ReservationPlanning.Confirmation confirm(@PathVariable UUID id, HttpServletRequest request) {
        return planning.confirm(id, auth.user(request));
    }

    @PostMapping("/reservations/{id}/actions")
    Object apply(@PathVariable long id, @Valid @RequestBody ActionInput input, HttpServletRequest request) {
        return actions.apply(id, input, auth.user(request));
    }
}
