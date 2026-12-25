package com.labflow.reservation;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.error.ApiException;
import com.labflow.device.DeviceService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationPlanning {
    private static final Duration MAX_WINDOW = Duration.ofDays(7);
    private static final int MAX_SLOTS = 5;
    private final Db db;
    private final DeviceService devices;
    private final ReservationService reservations;

    public enum AvailabilityReason { AVAILABLE, NO_SLOT, MAINTENANCE, OVERDUE_LOAN }
    public record Slot(LocalDateTime startAt, LocalDateTime endAt) {}
    public record Availability(long deviceId, AvailabilityReason reason, List<Slot> slots) {}
    public record Proposal(String proposalId, long deviceId, LocalDateTime startAt, LocalDateTime endAt,
                           String purpose, LocalDateTime expiresAt) {}
    public record Confirmation(long reservationId, String status) {}

    public ReservationPlanning(Db db, DeviceService devices, ReservationService reservations) {
        this.db = db;
        this.devices = devices;
        this.reservations = reservations;
    }

    public Availability availability(long deviceId, LocalDateTime windowStart, LocalDateTime windowEnd,
                                     int durationMinutes, Auth.User user, Long rescheduleId) {
        requireSecondPrecision(windowStart, windowEnd);
        Duration window = Duration.between(windowStart, windowEnd);
        Duration duration = Duration.ofMinutes(durationMinutes);
        if (durationMinutes <= 0 || window.compareTo(duration) < 0 || window.compareTo(MAX_WINDOW) > 0) {
            throw new ApiException(400, "查询窗口须覆盖预约时长，且最长 7 天");
        }
        LocalDateTime now = Db.now();
        if (!windowEnd.isAfter(now)) throw new ApiException(400, "查询窗口须包含未来时间");
        var device = db.one("SELECT status FROM equipment WHERE id=?", deviceId);
        var reason = unavailableReason(deviceId, device);
        if (reason != AvailabilityReason.AVAILABLE) return new Availability(deviceId, reason, List.of());

        LocalDateTime nextMinute = now.withSecond(0).plusMinutes(1);
        LocalDateTime cursor = windowStart.isAfter(nextMinute) ? windowStart : nextMinute;
        List<Slot> slots = new ArrayList<>();
        for (var occupied : occupiedSlots(deviceId, cursor, windowEnd, user.id(), rescheduleId)) {
            addSlots(slots, cursor, Db.time(occupied, "start_at"), duration);
            if (slots.size() == MAX_SLOTS) break;
            LocalDateTime occupiedEnd = Db.time(occupied, "end_at");
            if (occupiedEnd.isAfter(cursor)) cursor = occupiedEnd;
        }
        addSlots(slots, cursor, windowEnd, duration);
        return new Availability(deviceId, slots.isEmpty() ? AvailabilityReason.NO_SLOT : reason, slots);
    }

    private void addSlots(List<Slot> slots, LocalDateTime start, LocalDateTime end, Duration duration) {
        while (slots.size() < MAX_SLOTS && Duration.between(start, end).compareTo(duration) >= 0) {
            LocalDateTime slotEnd = start.plus(duration);
            slots.add(new Slot(start, slotEnd));
            start = slotEnd;
        }
    }

    @Transactional
    public Proposal propose(ReservationInput input, Auth.User user) {
        var device = devices.lockDevice(input.deviceId());
        requireAvailable(input, device, user);
        String id = UUID.randomUUID().toString();
        LocalDateTime expiresAt = Db.now().plusMinutes(10);
        db.jdbc.update("""
            INSERT INTO reservation_proposal(id,user_id,device_id,start_at,end_at,purpose,expires_at)
            VALUES(?,?,?,?,?,?,?)
            """, id, user.id(), input.deviceId(), input.startAt(), input.endAt(), input.purpose(), expiresAt);
        return new Proposal(id, input.deviceId(), input.startAt(), input.endAt(), input.purpose(), expiresAt);
    }

    @Transactional
    public Confirmation confirm(UUID id, Auth.User user) {
        var proposal = db.one("SELECT * FROM reservation_proposal WHERE id=? AND user_id=? FOR UPDATE",
            id.toString(), user.id());
        if (proposal.get("reservation_id") instanceof Number reservationId) {
            return confirmation(reservations.reservation(reservationId.longValue()));
        }
        var input = new ReservationInput(Db.number(proposal, "device_id"), Db.time(proposal, "start_at"),
            Db.time(proposal, "end_at"), proposal.get("purpose").toString());
        var device = devices.lockDevice(input.deviceId());
        if (!Db.time(proposal, "expires_at").isAfter(Db.now()) || input.startAt().isBefore(Db.now())) {
            throw new ApiException(410, "预约草案已失效，请重新查询时段");
        }
        requireAvailable(input, device, user);
        var reservation = reservations.submitReservation(input, user, device);
        db.jdbc.update("UPDATE reservation_proposal SET reservation_id=? WHERE id=?",
            Db.number(reservation, "id"), id.toString());
        return confirmation(reservation);
    }

    private Confirmation confirmation(Map<String,Object> reservation) {
        return new Confirmation(Db.number(reservation, "id"), reservation.get("status").toString());
    }

    private void requireAvailable(ReservationInput input, Map<String,Object> device, Auth.User user) {
        ReservationService.validateReservationTimes(input);
        switch (unavailableReason(input.deviceId(), device)) {
            case MAINTENANCE -> throw new ApiException(409, "设备正在维修，暂时不能预约");
            case OVERDUE_LOAN -> throw new ApiException(409, "设备尚未归还，请重新选择设备");
            default -> { }
        }
        if (!occupiedSlots(input.deviceId(), input.startAt(), input.endAt(), user.id(), null).isEmpty()) {
            throw new ApiException(409, "时段已被占用，请重新查询时段");
        }
    }

    private void requireSecondPrecision(LocalDateTime start, LocalDateTime end) {
        if (start.getNano() != 0 || end.getNano() != 0) throw new ApiException(400, "预约时间精度须为整秒");
    }

    private AvailabilityReason unavailableReason(long deviceId, Map<String,Object> device) {
        if ("MAINTENANCE".equals(device.get("status"))) return AvailabilityReason.MAINTENANCE;
        if ("BORROWED".equals(device.get("status")) && db.count("""
            SELECT COUNT(*) FROM loan WHERE device_id=? AND returned_at IS NULL AND due_at<=?
            """, deviceId, Db.now()) > 0) {
            return AvailabilityReason.OVERDUE_LOAN;
        }
        return AvailabilityReason.AVAILABLE;
    }

    private List<Map<String,Object>> occupiedSlots(long deviceId, LocalDateTime start, LocalDateTime end,
                                                   long userId, Long rescheduleId) {
        // 待审批只占用申请人自己的候选时段。改约时仅可忽略本人的原预约。
        return db.rows("""
            SELECT start_at,end_at FROM %s
            WHERE device_id=? AND start_at<? AND end_at>?
              AND (status IN ('APPROVED','BORROWED') OR (user_id=? AND status='PENDING'))
              AND NOT (id=? AND user_id=? AND status IN ('PENDING','APPROVED'))
            ORDER BY start_at,end_at
            """.formatted(Db.shard(deviceId)), deviceId, end, start, userId,
            rescheduleId == null ? -1L : rescheduleId, userId);
    }
}
