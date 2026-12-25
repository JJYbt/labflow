package com.labflow.reservation;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.device.DeviceService;
import com.labflow.error.ApiException;
import com.labflow.loan.LoanService;
import com.labflow.maintenance.MaintenanceService;
import com.labflow.model.ActionInput;
import com.labflow.overview.ActivityLog;
import com.labflow.report.Reports;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationActions {
    private static final Map<String, String> ACTION_LABELS = Map.of(
        "approve", "通过预约", "reject", "驳回预约", "cancel", "取消预约",
        "borrow", "登记借出", "return", "完成归还"
    );

    private final Db db;
    private final DeviceService devices;
    private final ReservationService reservations;
    private final ReservationState state;
    private final LoanService loans;
    private final MaintenanceService maintenance;
    private final Reports reports;
    private final ActivityLog activity;

    public ReservationActions(Db db, DeviceService devices, ReservationService reservations,
                              ReservationState state, LoanService loans, MaintenanceService maintenance,
                              Reports reports, ActivityLog activity) {
        this.db = db;
        this.devices = devices;
        this.reservations = reservations;
        this.state = state;
        this.loans = loans;
        this.maintenance = maintenance;
        this.reports = reports;
        this.activity = activity;
    }

    @Transactional
    public Map<String, Object> apply(long id, ActionInput input, Auth.User user) {
        // 同一设备的审批、借还、维修先锁设备，再读取当前业务状态。
        long deviceId = Db.number(reservations.reservation(id), "device_id");
        var device = devices.lockDevice(deviceId);
        var reservation = db.one("SELECT * FROM " + Db.shard(id) + " WHERE id=? FOR UPDATE", id);
        String status = reservation.get("status").toString();
        String action = input.action();
        if (!(action.equals("cancel") || (action.equals("return") && !user.staff())) || Db.number(reservation, "user_id") != user.id()) {
            user.manage(Db.number(device, "lab_id"));
        }

        var details = new LinkedHashMap<String, Object>();
        switch (action) {
            case "approve" -> {
                ReservationState.requireStatus(status, "PENDING");
                approve(id, input, user, device, reservation);
            }
            case "reject" -> {
                ReservationState.requireStatus(status, "PENDING");
                state.change(id, "REJECTED");
                recordApproval(id, user, "REJECTED", input.note());
            }
            case "cancel" -> {
                if (!Set.of("PENDING", "APPROVED", "RESCHEDULE_REQUIRED").contains(status)) {
                    throw new ApiException(409, "当前状态不能取消");
                }
                state.change(id, "CANCELLED");
            }
            case "borrow" -> {
                ReservationState.requireStatus(status, "APPROVED");
                loans.recordBorrow(id, reservation, device);
                state.change(id, "BORROWED");
            }
            case "return" -> {
                ReservationState.requireStatus(status, "BORROWED");
                completeReturn(id, input, user, device, details);
            }
            default -> throw new ApiException(400, "不支持的操作");
        }
        activity.record(user, ACTION_LABELS.get(action) + " · " + device.get("name"), "reservation");
        var result = reservations.reservation(id);
        result.putAll(details);
        return result;
    }

    private void approve(long id, ActionInput input, Auth.User user,
                         Map<String, Object> device, Map<String, Object> reservation) {
        if (device.get("status").equals("MAINTENANCE")) {
            throw new ApiException(409, "设备正在维修");
        }
        var start = Db.time(reservation, "start_at");
        if (start.isBefore(Db.now())) {
            throw new ApiException(409, "预约开始时间已过，请重新申请");
        }
        var conflicts = db.rows("SELECT id FROM " + Db.shard(id) + """
             WHERE device_id=? AND id<>? AND status IN ('APPROVED','BORROWED')
             AND start_at<? AND end_at>? LIMIT 1
            """, device.get("id"), id, Db.time(reservation, "end_at"), start);
        if (!conflicts.isEmpty()) {
            throw new ApiException(409, "此时间段已有预约，请选择其他时段");
        }
        state.change(id, "APPROVED");
        recordApproval(id, user, "APPROVED", input.note());
    }

    private void completeReturn(long id, ActionInput input, Auth.User user,
                                Map<String, Object> device, Map<String, Object> details) {
        if (input.condition() != null && !Set.of("GOOD", "DAMAGED").contains(input.condition())) {
            throw new ApiException(400, "请选择有效的验收结果");
        }
        String note = input.note();
        boolean damaged = "DAMAGED".equals(input.condition());
        if (damaged && (note == null || note.isBlank())) {
            throw new ApiException(400, "请描述发现的异常");
        }
        if (note != null && note.length() > 500) {
            throw new ApiException(400, "归还备注最多 500 字");
        }
        long deviceId = Db.number(device, "id");
        loans.recordReturn(id, device, user, note);
        state.change(id, "COMPLETED");
        var report = new LinkedHashMap<String, Object>();
        report.put("type", "RETURN_INSPECTION");
        report.put("deviceId", deviceId);
        report.put("reservationId", id);
        report.put("inspector", user.name());
        report.put("selfReturn", !user.staff());
        report.put("condition", damaged ? "DAMAGED" : "GOOD");
        report.put("notes", note == null ? "" : note);
        report.put("checks", input.checks() == null ? List.of() : input.checks());
        if (damaged) {
            long maintenanceId = maintenance.openForDamagedReturn(device, user, note);
            report.put("maintenanceOrderId", maintenanceId);
            details.put("maintenanceOrderId", maintenanceId);
        }
        details.put("reportId", reports.save(report));
    }

    private void recordApproval(long id, Auth.User user, String decision, String note) {
        db.jdbc.update("INSERT INTO approval_record(reservation_id,actor_id,decision,note,created_at) VALUES(?,?,?,?,?)",
            id, user.id(), decision, note == null ? "" : note, Db.now());
    }
}
