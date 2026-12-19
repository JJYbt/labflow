package com.labflow.report;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.error.ApiException;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Reports {
    private final Db db;
    private final ObjectMapper json;

    public Reports(Db db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String save(Map<String, Object> report) {
        String id = UUID.randomUUID().toString();
        var createdAt = Db.now();
        report.put("_id", id);
        report.put("createdAt", createdAt.toString());
        report.put("schemaVersion", 1);
        try {
            db.jdbc.update("INSERT INTO equipment_report(id,payload,created_at) VALUES(?,?,?)",
                id, json.writeValueAsString(report), createdAt);
            return id;
        } catch (JsonProcessingException e) {
            throw new ApiException(400, "报告格式不正确");
        }
    }

    public Map<String, Object> read(String id, Auth.User user) {
        user.requireStaff();
        if (!id.matches("[a-f0-9-]{36}")) throw new ApiException(400, "报告编号无效");
        String payload = (String) db.one("SELECT payload FROM equipment_report WHERE id=?", id).get("payload");
        try {
            Map<String, Object> report = json.readValue(payload, new TypeReference<>() {});
            if (report.get("deviceId") instanceof Number deviceId) {
                var device = db.one("SELECT lab_id FROM equipment WHERE id=?", deviceId.longValue());
                user.manage(Db.number(device, "lab_id"));
            }
            return report;
        } catch (JsonProcessingException e) {
            throw new ApiException(503, "报告存储暂时不可用");
        }
    }
}
