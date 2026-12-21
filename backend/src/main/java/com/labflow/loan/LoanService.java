package com.labflow.loan;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.database.EquipmentRecordScope;
import com.labflow.error.ApiException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoanService {
    private final Db db;
    public LoanService(Db db) {
        this.db = db;
    }

    public List<Map<String, Object>> active(Auth.User user) {
        return list(user,false);
    }

    public List<Map<String,Object>> list(Auth.User user, boolean history) {
        var parameters = new ArrayList<Object>();
        parameters.add(Db.now());
        String scope = EquipmentRecordScope.forUser(user, parameters, "l");
        return db.rows("""
            SELECT l.*,d.name device_name,d.code device_code,d.image_url,d.lab_id,u.name user_name,lab.name lab_name,
                GREATEST(0, TIMESTAMPDIFF(MINUTE, l.due_at, ?)) overdue_minutes
            FROM loan l
            JOIN equipment d ON d.id=l.device_id JOIN app_user u ON u.id=l.user_id
            JOIN laboratory lab ON lab.id=d.lab_id
            WHERE 1=1
            """ + scope + (history ? " ORDER BY l.returned_at IS NULL DESC,l.borrowed_at DESC" : " AND l.returned_at IS NULL ORDER BY l.due_at"), parameters.toArray());
    }

    public boolean hasOverdue(long userId) {
        return db.count("SELECT COUNT(*) FROM loan WHERE user_id=? AND returned_at IS NULL AND due_at<?",
            userId, Db.now()) > 0;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordBorrow(long reservationId, Map<String, Object> reservation, Map<String, Object> device) {
        if (!device.get("status").equals("AVAILABLE")) {
            throw new ApiException(409, "设备当前不可借出");
        }
        var due = Db.time(reservation, "end_at");
        if (Db.time(reservation, "start_at").isAfter(Db.now().plusHours(1)) || !due.isAfter(Db.now())) {
            throw new ApiException(409, "可在预约开始前 1 小时至结束前办理借出");
        }
        long userId = Db.number(reservation, "user_id");
        if (hasOverdue(userId)) {
            throw new ApiException(409, "借用人存在逾期记录，请先归还");
        }
        db.jdbc.update("INSERT INTO loan(reservation_id,device_id,user_id,borrowed_at,due_at) VALUES(?,?,?,?,?)",
            reservationId, Db.number(device, "id"), userId, Db.now(), due);
        db.jdbc.update("UPDATE equipment SET status='BORROWED' WHERE id=?", device.get("id"));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordReturn(long reservationId, long deviceId, String note) {
        int updated = db.jdbc.update(
            "UPDATE loan SET returned_at=?,condition_note=? WHERE reservation_id=? AND returned_at IS NULL",
            Db.now(), note, reservationId);
        if (updated != 1) {
            throw new ApiException(409, "当前预约没有待归还的借用记录");
        }
        db.jdbc.update("UPDATE equipment SET status='AVAILABLE' WHERE id=?", deviceId);
    }
}
