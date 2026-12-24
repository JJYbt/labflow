package com.labflow.catalog;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.error.ApiException;
import com.labflow.overview.ActivityLog;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {
    private final Db db;
    private final ActivityLog activity;

    public CatalogService(Db db, ActivityLog activity) {
        this.db = db;
        this.activity = activity;
    }

    // 已有库的两个目录均为非自增主键。锁定固定角色行，让空表首次分配和后续分配串行完成。
    private void lockCatalog(Auth.User user) {
        user.requireAdmin();
        db.one("SELECT code FROM sys_role WHERE code='ADMIN' FOR UPDATE");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> addLab(Auth.User user, String name, String location) {
        lockCatalog(user);
        if (db.count("SELECT COUNT(*) FROM laboratory WHERE name=? AND location=?", name, location) > 0)
            throw new ApiException(409, "该位置已存在同名实验室");
        long id = db.count("SELECT COALESCE(MAX(id),0)+1 FROM laboratory");
        db.jdbc.update("INSERT INTO laboratory(id,name,location) VALUES(?,?,?)", id, name, location);
        activity.record(user, "添加了实验室 · " + name, "laboratory");
        return Map.of("id", id, "name", name, "location", location);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> addCategory(Auth.User user, String name) {
        lockCatalog(user);
        if (db.count("SELECT COUNT(*) FROM category WHERE name=?", name) > 0)
            throw new ApiException(409, "该设备分类已存在");
        long id = db.count("SELECT COALESCE(MAX(id),0)+1 FROM category");
        db.jdbc.update("INSERT INTO category(id,name) VALUES(?,?)", id, name);
        activity.record(user, "添加了设备分类 · " + name, "category");
        return Map.of("id", id, "name", name);
    }
}
