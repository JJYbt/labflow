package com.labflow.report;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.error.ApiException;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.*;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import jakarta.annotation.PreDestroy;
import java.nio.file.*;
import java.util.*;

/** SQL outbox 与业务事务一起提交；后台幂等投递，避免跨库部分成功。 */
@Service
public class Reports {
    private final Db db; private final ObjectMapper json;
    private final Path directory; private final MongoClient mongo;
    public final String mode;
    public Reports(Db db,ObjectMapper json,@Value("${app.data-dir}") String dir,@Value("${app.reports}") String mode,@Value("${app.mongo-uri}") String uri) throws Exception {
        this.db=db;this.json=json;this.mode=mode;directory=Path.of(dir,"reports").toAbsolutePath();Files.createDirectories(directory);
        mongo=mode.equals("mongo")?MongoClients.create(uri):null;
    }
    public String enqueue(Map<String,Object> report) {
        try {
            String id=UUID.randomUUID().toString();report.put("_id",id);report.put("createdAt",Db.now().toString());report.put("schemaVersion",1);
            db.jdbc.update("INSERT INTO report_outbox(id,payload,delivery_status,attempts,created_at) VALUES(?,?,'PENDING',0,?)",id,json.writeValueAsString(report),Db.now());return id;
        } catch(java.io.IOException e) { throw new ApiException(400,"报告格式不正确"); }
    }
    @Scheduled(fixedDelay=5000,initialDelay=8000) public void deliver() {
        for(var row:db.rows("SELECT id,payload FROM report_outbox WHERE delivery_status<>'DELIVERED' AND attempts<100 ORDER BY created_at LIMIT 20")) {
            String id=row.get("id").toString(),payload=row.get("payload").toString();
            try {
                if(mongo!=null) mongo.getDatabase("labflow").getCollection("equipment_reports").replaceOne(new Document("_id",id),Document.parse(payload),new ReplaceOptions().upsert(true));
                else {Path temp=directory.resolve(id+".tmp");Files.writeString(temp,payload);Files.move(temp,directory.resolve(id+".json"),StandardCopyOption.REPLACE_EXISTING);}
                db.jdbc.update("UPDATE report_outbox SET delivery_status='DELIVERED',attempts=attempts+1 WHERE id=?",id);
            } catch(Exception e) { db.jdbc.update("UPDATE report_outbox SET delivery_status='PENDING',attempts=attempts+1 WHERE id=?",id); }
        }
    }
    public Map<String,Object> read(String id,Auth.User user) {
        user.requireStaff();
        if(!id.matches("[a-f0-9-]{36}")) throw new ApiException(400,"报告编号无效");
        var outbox=db.one("SELECT payload,delivery_status FROM report_outbox WHERE id=?",id);
        try {
            @SuppressWarnings("unchecked") Map<String,Object> metadata=json.readValue(outbox.get("payload").toString(),Map.class);
            if(metadata.get("deviceId") instanceof Number deviceId) user.manage(Db.number(db.one("SELECT lab_id FROM equipment WHERE id=?",deviceId.longValue()),"lab_id"));
            if(!outbox.get("delivery_status").equals("DELIVERED")) throw new ApiException(409,"报告正在保存，请稍后重试");
            if(mongo!=null) { var doc=mongo.getDatabase("labflow").getCollection("equipment_reports").find(new Document("_id",id)).first();if(doc==null) throw new ApiException(404,"报告不存在");return doc; }
            return json.readValue(Files.readString(directory.resolve(id+".json")),Map.class);
        } catch(ApiException e) {throw e;} catch(Exception e) {throw new ApiException(503,"报告存储暂时不可用");}
    }
    @PreDestroy public void close() { if(mongo!=null) mongo.close(); }
}
