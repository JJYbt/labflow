package com.labflow.database;

import java.time.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.seed-samples",havingValue="true")
@Component @Order(1)
public class Seed implements CommandLineRunner {
    private final Db db;
    public Seed(Db db) {this.db=db;}
    @Override @Transactional public void run(String...args) {
        if(db.count("SELECT COUNT(*) FROM app_user")>0) return;
        db.jdbc.update("INSERT INTO laboratory(id,name,location) VALUES(1,'电子创新实验室','科技楼 A302'),(2,'先进制造实验室','工程楼 B105'),(3,'光学与材料实验室','科研楼 C201')");
        db.jdbc.update("INSERT INTO sys_role(code,name) VALUES('ADMIN','系统管理员'),('MANAGER','实验室管理员'),('STUDENT','学生')");
        String hash=new BCryptPasswordEncoder().encode("Labflow123!");
        db.jdbc.update("INSERT INTO app_user(username,name,password_hash,managed_lab_id) VALUES('admin','林老师',?,1),('manager','陈老师',?,1),('student','周同学',?,NULL),('student2','许同学',?,NULL)",hash,hash,hash,hash);
        db.jdbc.update("INSERT INTO user_role VALUES(1,'ADMIN'),(1,'MANAGER'),(2,'MANAGER'),(3,'STUDENT'),(4,'STUDENT')");
        db.jdbc.update("INSERT INTO category(id,name) VALUES(1,'电子测量'),(2,'光学仪器'),(3,'加工制造'),(4,'分析检测')");
        db.jdbc.update("INSERT INTO tag(id,name) VALUES(1,'新手友好'),(2,'高精度'),(3,'需操作培训'),(4,'热门设备')");
        String[][] items={
            {"数字示波器","DS-2100 · 100 MHz / 4 通道","1","1","oscilloscope","捕捉每一个信号细节。支持四通道同步测量与波形导出，适用于电路实验与信号分析。"},
            {"生物显微镜","OPT-400 · 40–400×","2","3","microscope","从细节看见更多。配备多倍率物镜与可调光源，适用于材料观察和基础显微实验。"},
            {"桌面 3D 打印机","FORM-3 · FDM 成型","3","2","printer","让想法成为实物。支持 PLA 材料，适用于结构验证、实验夹具与创意原型制作。"},
            {"紫外可见分光光度计","UV-1800 · 光谱分析","4","3","spectrometer","提供稳定的吸光度测量与光谱扫描，用于溶液分析和材料表征。"},
            {"工业数字相机","CAM-24 · 2400 万像素","2","3","camera","记录实验的每个瞬间。支持手动曝光和图像采集，适用于光学实验与视觉研究。"},
            {"精密直流电源","PSU-300 · 双路输出","1","1","power","为实验提供稳定动力。双路独立可调输出，支持过流保护和电压电流实时显示。"},
            {"函数信号发生器","FG-80 · 双通道","1","1","oscilloscope","提供正弦波、方波和任意波形输出，适合模拟电路与信号处理实验。"},
            {"高速台式离心机","CF-16 · 恒速分离","4","3","spectrometer","支持转速与时间设置，用于实验样品分离；使用前请完成配平检查。"},
            {"数控精密雕刻机","CNC-3 · 三轴加工","3","2","printer","支持三轴精密加工，用于软质材料原型与电路板打样。"},
            {"红外热成像仪","IR-320 · 非接触测温","2","1","camera","观察温度分布与热点，用于电路散热测试和热学实验。"},
            {"高精度数字万用表","DMM-650 · 台式测量","1","1","power","支持电压、电流与电阻测量，适合精密电路调试。"},
            {"金相显微镜","MET-500 · 反射观察","2","3","microscope","用于金属和材料表面微观结构观察，支持明场照明。"}};
        for(int i=0;i<items.length;i++) {var x=items[i];long id=db.insert("INSERT INTO equipment(code,name,model,category_id,lab_id,status,description,image_url,created_at) VALUES(?,?,?,?,?,'AVAILABLE',?,?,?)",String.format("LF-%03d",i+1),x[0],x[1],Long.parseLong(x[2]),Long.parseLong(x[3]),x[5],"/assets/"+x[4]+".svg",Db.now().minusDays(60));db.jdbc.update("INSERT INTO equipment_tag VALUES(?,?),(?,?)",id,i%3+1,id,4);}
        LocalDateTime now=Db.now();
        for(int i=0;i<72;i++) {
            long device=i%12+1,user=i%2+3;var start=now.minusDays(2+i*2).withHour(9).withMinute(0);long id=seedReservation(device,user,start,start.plusHours(3),"COMPLETED","课程实验 · 历史演示数据");
            db.jdbc.update("INSERT INTO loan(reservation_id,device_id,user_id,borrowed_at,due_at,returned_at,condition_note) VALUES(?,?,?,?,?,?,'验收通过')",id,device,user,start,start.plusHours(3),start.plusHours(2));
        }
        long borrowed=seedReservation(4,3,now.minusHours(1),now.plusHours(3),"BORROWED","材料分析课程实验");
        db.jdbc.update("INSERT INTO loan(reservation_id,device_id,user_id,borrowed_at,due_at) VALUES(?,4,3,?,?)",borrowed,now.minusHours(1),now.plusHours(3));db.jdbc.update("UPDATE equipment SET status='BORROWED' WHERE id=4");
        seedReservation(1,3,now.plusMinutes(30),now.plusHours(2),"PENDING","模拟电路信号采集实验");seedReservation(3,4,now.plusDays(1).withHour(9),now.plusDays(1).withHour(12),"PENDING","机械结构原型制作");seedReservation(2,3,now.plusDays(1).withHour(14),now.plusDays(1).withHour(16),"PENDING","显微观察与图像记录");
        seedReservation(6,4,now.plusMinutes(20),now.plusHours(2),"APPROVED","电源稳定性测试");
        db.jdbc.update("INSERT INTO maintenance_order(device_id,reporter_id,fault_type,description,status,created_at) VALUES(8,1,'机械故障','运行时出现异常振动，已暂停使用等待检查。','OPEN',?)",now.minusHours(4));db.jdbc.update("UPDATE equipment SET status='MAINTENANCE' WHERE id=8");
        db.jdbc.update("INSERT INTO activity(actor_id,message,kind,created_at) VALUES(3,'申请预约 · 数字示波器','reservation',?),(1,'登记借出 · 紫外可见分光光度计','reservation',?),(2,'提交维修工单 · 高速台式离心机','maintenance',?)",now.minusMinutes(5),now.minusHours(1),now.minusHours(4));
    }
    private long seedReservation(long device,long user,LocalDateTime start,LocalDateTime end,String status,String purpose) {
        long id=db.nextReservationId(device);db.jdbc.update("INSERT INTO "+Db.shard(id)+"(id,device_id,user_id,start_at,end_at,purpose,status,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?)",id,device,user,start,end,purpose,status,start.minusHours(2),start);return id;
    }
}
