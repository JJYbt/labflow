package com.labflow.overview;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class ActivityLog {
    private final Db db;

    public ActivityLog(Db db) {
        this.db = db;
    }

    public void record(Auth.User user, String message, String kind) {
        db.jdbc.update("INSERT INTO activity(actor_id,message,kind,created_at) VALUES(?,?,?,?)",
            user.id(), message, kind, Db.now());
    }

    List<Map<String, Object>> recent(Auth.User user) {
        String query = "SELECT a.*,u.name actor_name FROM activity a LEFT JOIN app_user u ON u.id=a.actor_id";
        if (user.admin()) return db.rows(query + " ORDER BY a.id DESC LIMIT 6");
        return db.rows(query + " WHERE a.actor_id=? ORDER BY a.id DESC LIMIT 6", user.id());
    }
}
