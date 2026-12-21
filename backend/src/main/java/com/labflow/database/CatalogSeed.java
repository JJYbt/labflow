package com.labflow.database;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Component
@Order(3)
@ConditionalOnProperty(name="app.demo", havingValue="true", matchIfMissing=true)
public class CatalogSeed implements CommandLineRunner {
    private final Db db;
    public CatalogSeed(Db db) { this.db = db; }

    @Override @Transactional
    public void run(String... args) {
        if (db.count("SELECT COUNT(*) FROM laboratory WHERE id IN (4,5)") > 0) return;
        db.jdbc.update("INSERT INTO laboratory VALUES(4,'智能计算实验室','信息楼 C402'),(5,'机器人实验室','工程楼 A108')");
        db.jdbc.update("INSERT INTO category VALUES(5,'计算资源'),(6,'机器人')");
        String hash = new BCryptPasswordEncoder().encode("Labflow123!");
        for (int lab=2; lab<=5; lab++) {
            if (db.count("SELECT COUNT(*) FROM app_user WHERE username=?", "manager"+lab)>0) continue;
            long id=db.insert("INSERT INTO app_user(username,name,password_hash,managed_lab_id) VALUES(?,?,?,?)",
                "manager"+lab, new String[]{"王老师","李老师","孙老师","吴老师"}[lab-2], hash, lab);
            db.jdbc.update("INSERT INTO user_role VALUES(?,'MANAGER')",id);
        }
        add("GPU", "GPU 云服务器", "16 vCPU · 64 GB · RTX 4090 24 GB", 5,4,"server",4,"用于深度学习训练与推理，配置 1 TB NVMe 存储。");
        add("DOG", "四足机器狗", "Go2 · 激光雷达 · 深度相机",6,5,"robot",3,"用于步态控制、环境感知和路径规划。");
        add("CPU","通用云服务器","8 vCPU · 32 GB · 500 GB SSD",5,4,"server",5,"用于容器部署和数据库实验。");
        add("SCOPE","生物显微镜","OPT-400 · 40–400×",2,3,"microscope",2,"用于细胞及组织观察。");
        add("DS","数字示波器","DS-2100 · 100 MHz / 4 通道",1,1,"oscilloscope",1,"用于电路调试。");
    }

    private void add(String prefix,String name,String model,int category,int lab,String image,int count,String description) {
        String extension = category>=5 ? ".jpg" : ".svg";
        for(int i=1;i<=count;i++) {
            db.jdbc.update("""
                INSERT INTO equipment(code,name,model,category_id,lab_id,status,description,image_url,created_at)
                VALUES(?,?,?,?,?,'AVAILABLE',?,?,?)
                """,prefix+"-0"+i,name,model,category,lab,description,"/assets/"+image+extension,Db.now());
        }
    }
}
