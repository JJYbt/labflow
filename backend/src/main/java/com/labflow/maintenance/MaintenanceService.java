package com.labflow.maintenance;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.device.DeviceService;
import com.labflow.error.ApiException;
import com.labflow.model.ActionInput;
import com.labflow.overview.ActivityLog;
import com.labflow.report.Reports;
import com.labflow.reservation.ReservationState;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaintenanceService {
    private final Db db;
    private final DeviceService devices;
    private final ReservationState reservationState;
    private final Reports reports;
    private final ActivityLog activity;

    public MaintenanceService(Db db, DeviceService devices, ReservationState reservationState,
                              Reports reports, ActivityLog activity) {
        this.db = db;
        this.devices = devices;
        this.reservationState = reservationState;
        this.reports = reports;
        this.activity = activity;
    }

    public List<Map<String, Object>> maintenance(Auth.User user) {
        String query = """
            SELECT m.*,d.code,d.name device_name,d.image_url,d.lab_id,l.name lab_name,u.name reporter_name
            FROM maintenance_order m JOIN equipment d ON d.id=m.device_id
            JOIN laboratory l ON l.id=d.lab_id JOIN app_user u ON u.id=m.reporter_id
            """;
        String order = " ORDER BY m.created_at DESC";
        if (user.staff() && !user.admin()) {
            return db.rows(query + " WHERE d.lab_id=?" + order, user.labId());
        }
        if (!user.staff()) return db.rows(query+" WHERE m.reporter_id=?"+order,user.id());
        return db.rows(query + order);
    }

    @Transactional
    public Map<String, Object> createMaintenance(MaintenanceInput input, Auth.User user) {
        var device = devices.lockDevice(input.deviceId());
        if (user.staff()) user.manage(Db.number(device, "lab_id"));
        if ("MAINTENANCE".equals(device.get("status"))) {
            throw new ApiException(409, "设备正在维修，请勿重复提交工单");
        }
        if (user.staff() && device.get("status").equals("BORROWED")) {
            throw new ApiException(409, "设备正在借出，请先办理归还验收");
        }
        return openOrder(device, user, input.faultType(), input.description());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long openForDamagedReturn(Map<String, Object> device, Auth.User user, String description) {
        long deviceId=Db.number(device,"id");
        var existing=db.rows("SELECT id FROM maintenance_order WHERE device_id=? AND status='OPEN'",deviceId);
        if (!existing.isEmpty()) {
            suspend(deviceId);
            return Db.number(existing.getFirst(),"id");
        }
        var order=openOrder(device, user, "归还异常", description);
        if (!user.staff()) suspend(deviceId);
        return Db.number(order, "id");
    }

    private Map<String, Object> openOrder(Map<String, Object> device, Auth.User user,
                                          String type, String description) {
        long deviceId = Db.number(device, "id");
        if (db.count("SELECT COUNT(*) FROM maintenance_order WHERE device_id=? AND status<>'COMPLETED'", deviceId) > 0) {
            throw new ApiException(409, "该设备已有未完成工单");
        }
        long id = db.insert("""
            INSERT INTO maintenance_order(device_id,reporter_id,fault_type,description,status,created_at)
            VALUES(?,?,?,?,'OPEN',?)
            """, deviceId, user.id(), type, description, Db.now());
        if (user.staff()) suspend(deviceId);
        activity.record(user, "提交维修工单 · " + device.get("name"), "maintenance");
        return db.one("SELECT * FROM maintenance_order WHERE id=?", id);
    }

    private void suspend(long deviceId) {
        db.jdbc.update("UPDATE equipment SET status='MAINTENANCE' WHERE id=?",deviceId);
        reservationState.rescheduleApproved(deviceId);
    }

    @Transactional
    public Map<String, Object> maintenanceAction(long id, ActionInput input, Auth.User user) {
        var original = db.one("SELECT device_id FROM maintenance_order WHERE id=?", id);
        var device = devices.lockDevice(Db.number(original, "device_id"));
        user.manage(Db.number(device, "lab_id"));
        var order = db.one("SELECT status FROM maintenance_order WHERE id=? FOR UPDATE", id);
        String status = order.get("status").toString();
        String message;
        switch (input.action()) {
            case "start" -> {
                requireStatus(status, "OPEN");
                if ("BORROWED".equals(device.get("status"))) throw new ApiException(409,"请先办理归还");
                suspend(Db.number(device,"id"));
                db.jdbc.update("UPDATE maintenance_order SET status='IN_PROGRESS' WHERE id=?", id);
                message = "开始检修";
            }
            case "complete" -> {
                requireStatus(status, "IN_PROGRESS");
                completeOrder(id, Db.number(device, "id"), input, user);
                message = "完成维修";
            }
            default -> throw new ApiException(400, "不支持的操作");
        }
        activity.record(user, message + " · " + device.get("name"), "maintenance");
        return db.one("SELECT * FROM maintenance_order WHERE id=?", id);
    }

    private void completeOrder(long orderId, long deviceId, ActionInput input, Auth.User user) {
        if (input.note() == null || input.note().isBlank()) {
            throw new ApiException(400, "请填写维修结果");
        }
        // 兼容未提供检查项目的旧接口调用；明确未通过的复测不得恢复设备。
        if (input.checks() != null && input.checks().stream()
                .anyMatch(check -> check == null || !Boolean.TRUE.equals(check.get("passed")))) {
            throw new ApiException(400, "维修复测未通过，不能恢复设备使用");
        }
        var report = new LinkedHashMap<String, Object>();
        report.put("type", "MAINTENANCE");
        report.put("deviceId", deviceId);
        report.put("orderId", orderId);
        report.put("technician", user.name());
        report.put("resolution", input.note());
        report.put("checks", input.checks() == null ? List.of() : input.checks());
        String reportId = reports.save(report);
        db.jdbc.update("""
            UPDATE maintenance_order SET status='COMPLETED',completed_at=?,resolution=?,report_id=? WHERE id=?
            """, Db.now(), input.note(), reportId, orderId);
        db.jdbc.update("UPDATE equipment SET status='AVAILABLE' WHERE id=?", deviceId);
    }

    private void requireStatus(String actual, String expected) {
        if (!actual.equals(expected)) {
            throw new ApiException(409, "记录已处理或状态不允许，请刷新");
        }
    }
}
