package com.labflow.device;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.overview.ActivityLog;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceService {
    private static final String DEVICE_DETAILS = """
        SELECT d.*,c.name category_name,l.name lab_name,l.location
        FROM equipment d JOIN category c ON c.id=d.category_id JOIN laboratory l ON l.id=d.lab_id
        """;

    private final Db db;
    private final ActivityLog activity;

    public DeviceService(Db db, ActivityLog activity) {
        this.db = db;
        this.activity = activity;
    }

    public Map<String, Object> references(Auth.User user) {
        return Map.of(
            "categories", db.rows("SELECT * FROM category ORDER BY id"),
            "labs", user.staff() && !user.admin()
                ? db.rows("SELECT * FROM laboratory WHERE id=?", user.labId())
                : db.rows("SELECT * FROM laboratory ORDER BY id"),
            "tags", db.rows("SELECT * FROM tag ORDER BY id")
        );
    }

    public Map<String, Object> devices(Auth.User user, String search, Long category, String status, int page, int size) {
        page = Math.max(0, page);
        size = Math.clamp(size, 1, 30);
        var parameters = new ArrayList<Object>();
        var where = new StringBuilder(" WHERE 1=1");
        if (user.staff() && !user.admin()) {
            where.append(" AND d.lab_id=?");
            parameters.add(user.labId());
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (d.name LIKE ? OR d.model LIKE ? OR d.code LIKE ?)");
            String pattern = "%" + search.trim() + "%";
            parameters.addAll(List.of(pattern, pattern, pattern));
        }
        if (category != null && category > 0) {
            where.append(" AND d.category_id=?");
            parameters.add(category);
        }
        if (status != null && !status.isBlank() && !status.equals("ALL")) {
            where.append(" AND d.status=?");
            parameters.add(status);
        }
        long total = db.count("SELECT COUNT(*) FROM equipment d" + where, parameters.toArray());
        parameters.add(size);
        parameters.add((long) page * size);
        var rows = db.rows(DEVICE_DETAILS + where + " ORDER BY d.id LIMIT ? OFFSET ?", parameters.toArray());
        for (var row : rows) {
            row.put("tags", db.jdbc.queryForList("""
                SELECT t.name FROM tag t JOIN equipment_tag et ON et.tag_id=t.id
                WHERE et.equipment_id=? ORDER BY t.id
                """, String.class, row.get("id")));
        }
        return Map.of("items", rows, "total", total, "page", page, "size", size);
    }

    private Map<String, Object> device(long id) {
        return db.one(DEVICE_DETAILS + " WHERE d.id=?", id);
    }

    public Map<String, Object> deviceDetail(Auth.User user, long id) {
        var result = device(id);
        if (user.staff()) user.manage(Db.number(result, "lab_id"));
        result.put("upcoming", db.rows("SELECT id,start_at,end_at,status FROM " + Db.shard(id) + """
             WHERE device_id=? AND end_at>? AND status IN ('APPROVED','BORROWED')
             ORDER BY start_at LIMIT 8
            """, id, Db.now()));
        result.put("tags", db.jdbc.queryForList("""
            SELECT t.name FROM tag t JOIN equipment_tag et ON et.tag_id=t.id WHERE et.equipment_id=?
            """, String.class, id));
        return result;
    }

    @Transactional
    public Map<String, Object> saveDevice(Long id, DeviceInput input, Auth.User user) {
        user.manage(input.labId());
        String image = "/assets/oscilloscope.svg";
        if (id != null) {
            var existing = lockDevice(id);
            user.manage(Db.number(existing, "lab_id"));
            image = existing.get("image_url").toString();
        }
        if (input.imageId() != null) {
            image = db.one("SELECT url FROM attachment WHERE id=? AND user_id=?", input.imageId(), user.id())
                .get("url").toString();
        }
        if (id == null) {
            id = db.insert("""
                INSERT INTO equipment(code,name,model,category_id,lab_id,status,description,image_url,created_at)
                VALUES(?,?,?,?,?,'AVAILABLE',?,?,?)
                """, input.code(), input.name(), input.model(), input.categoryId(), input.labId(),
                input.description(), image, Db.now());
        } else {
            db.jdbc.update("""
                UPDATE equipment SET code=?,name=?,model=?,category_id=?,lab_id=?,description=?,image_url=? WHERE id=?
                """, input.code(), input.name(), input.model(), input.categoryId(), input.labId(),
                input.description(), image, id);
        }
        db.jdbc.update("DELETE FROM equipment_tag WHERE equipment_id=?", id);
        if (input.tagIds() != null) {
            for (long tag : new HashSet<>(input.tagIds())) {
                db.jdbc.update("INSERT INTO equipment_tag(equipment_id,tag_id) VALUES(?,?)", id, tag);
            }
        }
        activity.record(user, "更新了设备 · " + input.name(), "device");
        return device(id);
    }

    public Map<String, Object> lockDevice(long deviceId) {
        return db.one("SELECT * FROM equipment WHERE id=? FOR UPDATE", deviceId);
    }
}
