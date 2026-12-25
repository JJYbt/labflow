package com.labflow.user;

import com.labflow.auth.Auth;
import com.labflow.auth.Registration;
import com.labflow.database.Db;
import com.labflow.error.ApiException;
import com.labflow.overview.ActivityLog;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

@Service
public class UserService {
    private final Db db;
    private final Auth auth;
    private final ActivityLog activity;

    public UserService(Db db, Auth auth, ActivityLog activity) {
        this.db = db;
        this.auth = auth;
        this.activity = activity;
    }

    public List<Map<String,Object>> users(Auth.User user) {
        user.requireAdmin(); var rows=db.rows("SELECT u.id,u.name,u.username,u.managed_lab_id,l.name lab_name FROM app_user u LEFT JOIN laboratory l ON l.id=u.managed_lab_id ORDER BY u.id");
        for(var r:rows) r.put("roles",db.jdbc.queryForList("SELECT role_code FROM user_role WHERE user_id=? ORDER BY role_code",String.class,r.get("id")));return rows;
    }
    @Transactional
    public Auth.User createUser(UserInput input, Auth.User actor) {
        actor.requireAdmin();
        var roles = validateRoles(input.roles(), input.labId());
        if (input.labId() != null && db.count("SELECT COUNT(*) FROM laboratory WHERE id=?", input.labId()) == 0) {
            throw new ApiException(400, "请选择有效的实验室");
        }
        var member = insertUser(input.username().strip(), input.name().strip(), input.password(), input.labId(), roles);
        activity.record(actor, "新建成员 · " + member.username(), "user");
        return member;
    }

    @Transactional
    public Auth.User registerStudent(Registration input) {
        var student = insertUser(input.username().strip(), input.name().strip(), input.password(), null, Set.of("STUDENT"));
        activity.record(student, "注册学生账号", "user");
        return student;
    }

    private Auth.User insertUser(String username, String name, String password, Long labId, Set<String> roles) {
        String passwordHash = auth.hashPassword(password);
        long id;
        try {
            id = db.insert("""
                INSERT INTO app_user(username,name,password_hash,managed_lab_id)
                VALUES(?,?,?,?)
                """, username, name, passwordHash, labId);
        } catch (DuplicateKeyException e) {
            throw new ApiException(409, "该账号已存在");
        }
        insertRoles(id, roles);
        return auth.byId(id);
    }

    @Transactional public void roles(long id,RolesInput in,Auth.User user) {
        user.requireAdmin(); var roles=validateRoles(in.roles(),in.labId());
        if(id==user.id()&&!roles.contains("ADMIN")) throw new ApiException(400,"请由另一位系统管理员调整您的管理员角色");
        db.one("SELECT id FROM app_user WHERE id=? FOR UPDATE",id);
        db.jdbc.update("UPDATE app_user SET managed_lab_id=? WHERE id=?",in.labId(),id);db.jdbc.update("DELETE FROM user_role WHERE user_id=?",id);
        insertRoles(id,roles);activity.record(user,"更新用户角色","user");
    }

    private Set<String> validateRoles(List<String> selectedRoles, Long labId) {
        var roles = new HashSet<>(selectedRoles);
        if (roles.isEmpty() || roles.contains(null) || !Set.of("ADMIN", "MANAGER", "STUDENT").containsAll(roles)) {
            throw new ApiException(400, "请选择有效角色");
        }
        if (roles.contains("MANAGER") && labId == null) {
            throw new ApiException(400, "请指定管理员所属实验室");
        }
        return roles;
    }

    private void insertRoles(long userId, Set<String> roles) {
        for (String role : roles) {
            db.jdbc.update("INSERT INTO user_role(user_id,role_code) VALUES(?,?)", userId, role);
        }
    }
}
