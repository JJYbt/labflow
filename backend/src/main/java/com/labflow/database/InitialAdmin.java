package com.labflow.database;

import com.labflow.auth.Auth;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name="app.seed-samples",havingValue="false",matchIfMissing=true)
public class InitialAdmin implements CommandLineRunner {
    private final Db db;
    private final Auth auth;
    private final String password;

    public InitialAdmin(Db db, Auth auth, @Value("${INITIAL_ADMIN_PASSWORD:}") String password) {
        this.db=db;
        this.auth=auth;
        this.password=password;
    }

    @Override @Transactional
    public void run(String... args) {
        if (db.count("SELECT COUNT(*) FROM app_user") != 0) return;
        if (password.isBlank() || password.length()<12)
            throw new IllegalStateException("首次初始化空库请设置 INITIAL_ADMIN_PASSWORD（至少 12 个字符），或明确启用 SEED_SAMPLES=true");
        for (String[] role : new String[][]{{"ADMIN","系统管理员"},{"MANAGER","实验室管理员"},{"STUDENT","学生"}}) {
            if (db.count("SELECT COUNT(*) FROM sys_role WHERE code=?",role[0])==0)
                db.jdbc.update("INSERT INTO sys_role(code,name) VALUES(?,?)",role[0],role[1]);
        }
        long id=db.insert("INSERT INTO app_user(username,name,password_hash) VALUES(?,?,?)",
            "admin","系统管理员",auth.hashPassword(password));
        db.jdbc.update("INSERT INTO user_role(user_id,role_code) VALUES(?,'ADMIN')",id);
    }
}
