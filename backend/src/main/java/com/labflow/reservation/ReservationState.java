package com.labflow.reservation;

import com.labflow.database.Db;
import com.labflow.error.ApiException;
import org.springframework.stereotype.Service;

@Service
public class ReservationState {
    private final Db db;
    public ReservationState(Db db) {
        this.db = db;
    }

    void change(long id, String after) {
        db.jdbc.update("UPDATE " + Db.shard(id) + " SET status=?,updated_at=? WHERE id=?", after, Db.now(), id);
    }

    public void rescheduleApproved(long deviceId) {
        var now = Db.now();
        db.jdbc.update("UPDATE " + Db.shard(deviceId)
            + " SET status='RESCHEDULE_REQUIRED', updated_at=? WHERE device_id=? AND status='APPROVED' AND end_at>?",
            now, deviceId, now);
    }

    static void requireStatus(String actual, String expected) {
        if (!actual.equals(expected)) {
            throw new ApiException(409, "记录已处理或状态不允许，请刷新");
        }
    }
}
