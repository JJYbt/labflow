package com.labflow.auth;

import com.labflow.database.Db;
import com.labflow.error.ApiException;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;

@Service
public class Auth {
    public record User(long id,String name,String username,Long labId,Set<String> roles) {
        public boolean admin() { return roles.contains("ADMIN"); }
        public boolean staff() { return admin()||roles.contains("MANAGER"); }
        public void requireStaff() { if(!staff()) throw new ApiException(403,"此操作需要实验室管理员权限"); }
        public void requireAdmin() { if(!admin()) throw new ApiException(403,"此操作需要系统管理员权限"); }
        public void manage(long lab) { requireStaff(); if(!admin()&&!Objects.equals(labId,lab)) throw new ApiException(403,"只能管理所属实验室"); }
    }
    private record Session(long userId,Instant expires) {}
    private final Map<String,Session> sessions=new ConcurrentHashMap<>();
    private final Db db;
    private final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder();
    private final SecureRandom random=new SecureRandom();
    public Auth(Db db) { this.db=db; }
    public User byId(long id) {
        var row=db.one("SELECT id,name,username,managed_lab_id FROM app_user WHERE id=?",id);
        var roles=new HashSet<>(db.jdbc.queryForList("SELECT role_code FROM user_role WHERE user_id=?",String.class,id));
        return new User(id,row.get("name").toString(),row.get("username").toString(),row.get("managed_lab_id")==null?null:Db.number(row,"managed_lab_id"),roles);
    }
    public Map<String,Object> login(String username,String password) {
        var rows=db.rows("SELECT id,password_hash FROM app_user WHERE username=?",username);
        if(rows.isEmpty()||!encoder.matches(password,rows.getFirst().get("password_hash").toString())) throw new ApiException(401,"账号或密码不正确");
        return issue(byId(Db.number(rows.getFirst(),"id")));
    }
    public String hashPassword(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(400, "密码最多 72 个 UTF-8 字节，请缩短密码");
        }
        return encoder.encode(password);
    }
    public Map<String,Object> issue(User user) {
        byte[] bytes=new byte[32]; random.nextBytes(bytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token,new Session(user.id,Instant.now().plusSeconds(8*3600)));
        return Map.of("token",token,"user",user);
    }
    public User user(HttpServletRequest request) {
        String header=request.getHeader("Authorization");
        if(header==null||!header.startsWith("Bearer ")) throw new ApiException(401,"请先登录");
        var session=sessions.get(header.substring(7));
        if(session==null||session.expires.isBefore(Instant.now())) throw new ApiException(401,"登录已过期，请重新登录");
        return byId(session.userId);
    }
    public void logout(HttpServletRequest request) { String header=request.getHeader("Authorization"); if(header!=null&&header.startsWith("Bearer ")) sessions.remove(header.substring(7)); }
    @Scheduled(fixedDelay=600000) public void cleanup() { sessions.entrySet().removeIf(e->e.getValue().expires.isBefore(Instant.now())); }
}
