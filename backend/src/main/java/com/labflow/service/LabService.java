package com.labflow.service;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.error.ApiException;
import com.labflow.model.RequestModels.ActionInput;


import com.labflow.model.RequestModels.DeviceInput;
import com.labflow.model.RequestModels.MaintenanceInput;
import com.labflow.model.RequestModels.ReservationInput;
import com.labflow.model.RequestModels.RolesInput;
import com.labflow.model.RequestModels.UserInput;
import com.labflow.report.Reports;


import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LabService {
    private final Db db;

    private final Reports reports;
    private final Auth auth;
    @Value("${app.db-kind}") String dbKind;
    public LabService(Db db,Reports reports,Auth auth) { this.db=db; this.reports=reports; this.auth=auth; }

    public Map<String,Object> references() { return Map.of("categories",db.rows("SELECT * FROM category ORDER BY id"),"labs",db.rows("SELECT * FROM laboratory ORDER BY id"),"tags",db.rows("SELECT * FROM tag ORDER BY id")); }
    public Map<String,Object> devices(String search,Long category,String status,int page,int size) {
        page=Math.max(0,page); size=Math.clamp(size,1,30);
        var args=new ArrayList<Object>(); var where=new StringBuilder(" WHERE 1=1");
        if(search!=null&&!search.isBlank()) { where.append(" AND (d.name LIKE ? OR d.model LIKE ? OR d.code LIKE ?)"); for(int i=0;i<3;i++) args.add("%"+search.trim()+"%"); }
        if(category!=null&&category>0) { where.append(" AND d.category_id=?"); args.add(category); }
        if(status!=null&&!status.isBlank()&&!status.equals("ALL")) { where.append(" AND d.status=?"); args.add(status); }
        long total=db.count("SELECT COUNT(*) FROM equipment d"+where,args.toArray());
        var paged=new ArrayList<>(args); paged.add(size); paged.add((long)page*size);
        var rows=db.rows("SELECT d.*,c.name category_name,l.name lab_name,l.location FROM equipment d JOIN category c ON c.id=d.category_id JOIN laboratory l ON l.id=d.lab_id"+where+" ORDER BY d.id LIMIT ? OFFSET ?",paged.toArray());
        for(var row:rows) row.put("tags",db.jdbc.queryForList("SELECT t.name FROM tag t JOIN equipment_tag et ON et.tag_id=t.id WHERE et.equipment_id=? ORDER BY t.id",String.class,row.get("id")));
        return Map.of("items",rows,"total",total,"page",page,"size",size);
    }
    public Map<String,Object> device(long id) { return db.one("SELECT d.*,c.name category_name,l.name lab_name,l.location FROM equipment d JOIN category c ON c.id=d.category_id JOIN laboratory l ON l.id=d.lab_id WHERE d.id=?",id); }
    public Map<String,Object> deviceDetail(long id,Auth.User user) {
        var result=device(id);
        result.put("upcoming",db.rows("SELECT id,start_at,end_at,status FROM "+Db.shard(id)+" WHERE device_id=? AND end_at>? AND status IN ('APPROVED','BORROWED') ORDER BY start_at LIMIT 8",id,Db.now()));
        result.put("tags",db.jdbc.queryForList("SELECT t.name FROM tag t JOIN equipment_tag et ON et.tag_id=t.id WHERE et.equipment_id=?",String.class,id));
        return result;
    }
    @Transactional public Map<String,Object> saveDevice(Long id,DeviceInput in,Auth.User user) {
        user.manage(in.labId());
        if(id!=null) user.manage(Db.number(device(id),"lab_id"));
        String image=id==null?"/assets/oscilloscope.svg":device(id).get("image_url").toString();
        if(in.imageId()!=null) image=db.one("SELECT url FROM attachment WHERE id=? AND user_id=?",in.imageId(),user.id()).get("url").toString();
        if(id==null) id=db.insert("INSERT INTO equipment(code,name,model,category_id,lab_id,status,description,image_url,created_at) VALUES(?,?,?,?,?,'AVAILABLE',?,?,?)",in.code(),in.name(),in.model(),in.categoryId(),in.labId(),in.description(),image,Db.now());
        else db.jdbc.update("UPDATE equipment SET code=?,name=?,model=?,category_id=?,lab_id=?,description=?,image_url=? WHERE id=?",in.code(),in.name(),in.model(),in.categoryId(),in.labId(),in.description(),image,id);
        db.jdbc.update("DELETE FROM equipment_tag WHERE equipment_id=?",id);
        if(in.tagIds()!=null) for(long tag:new HashSet<>(in.tagIds())) db.jdbc.update("INSERT INTO equipment_tag(equipment_id,tag_id) VALUES(?,?)",id,tag);
        activity(user,"更新了设备 · "+in.name(),"device"); return device(id);
    }
    private String scope(Auth.User user,List<Object> args,String alias) {
        if(user.admin()) return "";
        if(user.staff()) { args.add(user.labId()); return " AND d.lab_id=?"; }
        args.add(user.id()); return " AND "+alias+".user_id=?";
    }
    public Map<String,Object> reservations(Auth.User user,String status,int page,int size,Long deviceId) {
        page=Math.max(0,page); size=Math.clamp(size,1,50);
        var args=new ArrayList<Object>();
        String where=" WHERE 1=1";
        if(!user.admin()) {
            if(user.staff()) {where+=" AND r.device_id IN (SELECT id FROM equipment WHERE lab_id=?)";args.add(user.labId());}
            else {where+=" AND r.user_id=?";args.add(user.id());}
        }
        if(status!=null&&!status.isBlank()&&!status.equals("ALL")) { where+=" AND r.status=?"; args.add(status); }
        if(deviceId!=null) { where+=" AND r.device_id=?"; args.add(deviceId); }
        var tables=deviceId==null?List.of("reservation_0","reservation_1","reservation_2","reservation_3"):List.of(Db.shard(deviceId));
        long total=0,offset=(long)page*size;var branches=new ArrayList<String>();var queryArgs=new ArrayList<Object>();
        for(String table:tables) {
            total+=db.count("SELECT COUNT(*) FROM "+table+" r"+where,args.toArray());
            // Top-K 下推：每个分表最多取 offset+size 条，再在小结果集上关联与排序。
            branches.add("(SELECT r.* FROM "+table+" r"+where+" ORDER BY r.created_at DESC,r.id DESC LIMIT ?)");
            queryArgs.addAll(args);queryArgs.add(offset+size);
        }
        String candidates=String.join(" UNION ALL ",branches);
        String from=" FROM ("+candidates+") r JOIN equipment d ON d.id=r.device_id JOIN app_user u ON u.id=r.user_id JOIN laboratory lab ON lab.id=d.lab_id";
        queryArgs.add(size);queryArgs.add(offset);
        return Map.of("items",db.rows("SELECT r.*,d.name device_name,d.image_url,d.code device_code,d.lab_id,u.name user_name,lab.name lab_name"+from+" ORDER BY r.created_at DESC,r.id DESC LIMIT ? OFFSET ?",queryArgs.toArray()),"total",total,"page",page,"size",size);
    }
    @Transactional public Map<String,Object> reserve(ReservationInput in,Auth.User user) {
        return submitReservation(in,user,lockDevice(in.deviceId()));
    }
    Map<String,Object> lockDevice(long deviceId) {
        return db.one("SELECT * FROM equipment WHERE id=? FOR UPDATE",deviceId);
    }
    static void validateReservationTimes(ReservationInput in) {
        if(in.startAt().isBefore(Db.now())||!in.endAt().isAfter(in.startAt())||Duration.between(in.startAt(),in.endAt()).compareTo(Duration.ofDays(7))>0) throw new ApiException(400,"请选择未来的预约时间，单次预约最长 7 天");
    }
    Map<String,Object> submitReservation(ReservationInput in,Auth.User user,Map<String,Object> device) {
        validateReservationTimes(in);
        if(device.get("status").equals("MAINTENANCE")) throw new ApiException(409,"设备正在维修，暂时不能预约");
        if(db.count("SELECT COUNT(*) FROM loan WHERE user_id=? AND returned_at IS NULL AND due_at<?",user.id(),Db.now())>0) throw new ApiException(409,"请先归还逾期设备，再提交新预约");
        long id=db.nextReservationId(in.deviceId());
        db.jdbc.update("INSERT INTO "+Db.shard(id)+"(id,device_id,user_id,start_at,end_at,purpose,status,created_at,updated_at) VALUES(?,?,?,?,?,?,'PENDING',?,?)",id,in.deviceId(),user.id(),in.startAt(),in.endAt(),in.purpose(),Db.now(),Db.now());
        activity(user,"申请预约 · "+device.get("name"),"reservation"); return reservation(id);
    }
    public Map<String,Object> reservation(long id) { return db.one("SELECT * FROM "+Db.shard(id)+" WHERE id=?",id); }
    private void change(long id,String before,String after) {
        db.jdbc.update("UPDATE "+Db.shard(id)+" SET status=?,updated_at=? WHERE id=?",after,Db.now(),id);
        if(!dbKind.equals("mysql")) db.jdbc.update("INSERT INTO state_audit(reservation_id,old_status,new_status,created_at) VALUES(?,?,?,?)",id,before,after,Db.now());
    }
    @Transactional public Map<String,Object> reservationAction(long id,ActionInput in,Auth.User user) {
        var initial=reservation(id); long deviceId=Db.number(initial,"device_id");
        // 每一条修改链固定先锁设备，后锁预约，避免不同流程锁顺序相反。
        var device=lockDevice(deviceId);
        var r=db.one("SELECT * FROM "+Db.shard(id)+" WHERE id=? FOR UPDATE",id);
        String status=r.get("status").toString(), action=in.action();
        if(action.equals("cancel")) { if(Db.number(r,"user_id")!=user.id()) user.manage(Db.number(device,"lab_id")); }
        else user.manage(Db.number(device,"lab_id"));
        String returnReportId=null;
        Long maintenanceOrderId=null;
        switch(action) {
            case "approve" -> {
                requireStatus(status,"PENDING");
                if(dbKind.equals("mysql")) db.jdbc.update("CALL sp_approve_reservation(?,?)",id,user.id());
                else {
                    if(device.get("status").equals("MAINTENANCE")) throw new ApiException(409,"设备正在维修");
                    if(Db.time(r,"start_at").isBefore(Db.now())) throw new ApiException(409,"预约开始时间已过，请重新申请");
                    var conflicts=db.rows("SELECT id FROM "+Db.shard(id)+" WHERE device_id=? AND id<>? AND status IN ('APPROVED','BORROWED') AND start_at<? AND end_at>? FOR UPDATE",deviceId,id,Db.time(r,"end_at"),Db.time(r,"start_at"));
                    if(!conflicts.isEmpty()) throw new ApiException(409,"此时间段已有预约，请选择其他时段");
                    change(id,status,"APPROVED"); approval(id,user,"APPROVED",in.note());
                }
            }
            case "reject" -> { requireStatus(status,"PENDING"); change(id,status,"REJECTED"); approval(id,user,"REJECTED",in.note()); }
            case "cancel" -> { if(!Set.of("PENDING","APPROVED","RESCHEDULE_REQUIRED").contains(status)) throw new ApiException(409,"当前状态不能取消"); change(id,status,"CANCELLED"); }
            case "borrow" -> {
                requireStatus(status,"APPROVED");
                if(!device.get("status").equals("AVAILABLE")) throw new ApiException(409,"设备当前不可借出");
                if(Db.time(r,"start_at").isAfter(Db.now().plusHours(1))||!Db.time(r,"end_at").isAfter(Db.now())) throw new ApiException(409,"可在预约开始前 1 小时至结束前办理借出");
                if(db.count("SELECT COUNT(*) FROM loan WHERE user_id=? AND returned_at IS NULL AND due_at<?",r.get("user_id"),Db.now())>0) throw new ApiException(409,"借用人存在逾期记录，请先归还");
                db.jdbc.update("INSERT INTO loan(reservation_id,device_id,user_id,borrowed_at,due_at) VALUES(?,?,?,?,?)",id,deviceId,r.get("user_id"),Db.now(),Db.time(r,"end_at"));
                db.jdbc.update("UPDATE equipment SET status='BORROWED' WHERE id=?",deviceId); change(id,status,"BORROWED");
            }
            case "return" -> {
                requireStatus(status,"BORROWED");
                if(in.condition()!=null&&!Set.of("GOOD","DAMAGED").contains(in.condition())) throw new ApiException(400,"请选择有效的验收结果");
                boolean damaged="DAMAGED".equals(in.condition());
                if(damaged&&(in.note()==null||in.note().isBlank())) throw new ApiException(400,"请描述发现的异常");
                if(in.note()!=null&&in.note().length()>500) throw new ApiException(400,"归还备注最多 500 字");
                int updated=db.jdbc.update("UPDATE loan SET returned_at=?,condition_note=? WHERE reservation_id=? AND returned_at IS NULL",Db.now(),in.note(),id);
                if(updated!=1) throw new ApiException(409,"当前预约没有待归还的借用记录");
                db.jdbc.update("UPDATE equipment SET status='AVAILABLE' WHERE id=?",deviceId); change(id,status,"COMPLETED");
                var report=new LinkedHashMap<String,Object>(); report.put("type","RETURN_INSPECTION");report.put("deviceId",deviceId);report.put("reservationId",id);report.put("inspector",user.name());report.put("condition",damaged?"DAMAGED":"GOOD");report.put("notes",in.note()==null?"":in.note());report.put("checks",in.checks()==null?List.of():in.checks());
                                if(damaged) {
                    maintenanceOrderId=Db.number(createMaintenanceInternal(deviceId,user,"归还异常",in.note()),"id");
                    report.put("maintenanceOrderId",maintenanceOrderId);
                }
                returnReportId=reports.enqueue(report);
            }
            default -> throw new ApiException(400,"不支持的操作");
        }
        activity(user,Map.of("approve","通过预约","reject","驳回预约","cancel","取消预约","borrow","登记借出","return","完成归还").get(action)+" · "+device.get("name"),"reservation");
        var result=reservation(id);
        if(returnReportId!=null) result.put("reportId",returnReportId);
        if(maintenanceOrderId!=null) result.put("maintenanceOrderId",maintenanceOrderId);
        return result;
    }

    private void requireStatus(String actual,String expected) { if(!actual.equals(expected)) throw new ApiException(409,"记录已处理或状态不允许，请刷新"); }
    private void approval(long id,Auth.User user,String decision,String note) { db.jdbc.update("INSERT INTO approval_record(reservation_id,actor_id,decision,note,created_at) VALUES(?,?,?,?,?)",id,user.id(),decision,note==null?"":note,Db.now()); }
    public List<Map<String,Object>> loans(Auth.User user) {
        var args=new ArrayList<Object>(); var where=scope(user,args,"l");
        String overdue=dbKind.equals("mysql")?"fn_overdue_minutes(l.due_at,CURRENT_TIMESTAMP)":"GREATEST(0,DATEDIFF('MINUTE',l.due_at,CURRENT_TIMESTAMP))";
        return db.rows("SELECT l.*,d.name device_name,d.code device_code,d.image_url,d.lab_id,u.name user_name,lab.name lab_name,"+overdue+" overdue_minutes FROM loan l JOIN equipment d ON d.id=l.device_id JOIN app_user u ON u.id=l.user_id JOIN laboratory lab ON lab.id=d.lab_id WHERE l.returned_at IS NULL"+where+" ORDER BY l.due_at LIMIT 100",args.toArray());
    }

    public List<Map<String,Object>> maintenance(Auth.User user) {
        return db.rows("SELECT m.*,d.name device_name,d.image_url,d.lab_id,l.name lab_name,u.name reporter_name FROM maintenance_order m JOIN equipment d ON d.id=m.device_id JOIN laboratory l ON l.id=d.lab_id JOIN app_user u ON u.id=m.reporter_id"+(user.staff()&&!user.admin()?" WHERE d.lab_id="+user.labId():"")+" ORDER BY m.created_at DESC LIMIT 100");
    }
    @Transactional public Map<String,Object> createMaintenance(MaintenanceInput in,Auth.User user) {
        var d=lockDevice(in.deviceId()); user.manage(Db.number(d,"lab_id"));
        if(d.get("status").equals("BORROWED")) throw new ApiException(409,"设备正在借出，请先办理归还验收");
        return createMaintenanceInternal(in.deviceId(),user,in.faultType(),in.description());
    }
    private Map<String,Object> createMaintenanceInternal(long deviceId,Auth.User user,String type,String description) {
        if(db.count("SELECT COUNT(*) FROM maintenance_order WHERE device_id=? AND status<>'COMPLETED'",deviceId)>0) throw new ApiException(409,"该设备已有未完成工单");
        long id=db.insert("INSERT INTO maintenance_order(device_id,reporter_id,fault_type,description,status,created_at) VALUES(?,?,?,?,'OPEN',?)",deviceId,user.id(),type,description,Db.now());
        db.jdbc.update("UPDATE equipment SET status='MAINTENANCE' WHERE id=?",deviceId);
        var affected=db.rows("SELECT id,status FROM "+Db.shard(deviceId)+" WHERE device_id=? AND status='APPROVED' AND end_at>? FOR UPDATE",deviceId,Db.now());
        for(var r:affected) change(Db.number(r,"id"),"APPROVED","RESCHEDULE_REQUIRED");
        activity(user,"提交维修工单 · "+device(deviceId).get("name"),"maintenance");return db.one("SELECT * FROM maintenance_order WHERE id=?",id);
    }
    @Transactional public Map<String,Object> maintenanceAction(long id,ActionInput in,Auth.User user) {
        var original=db.one("SELECT * FROM maintenance_order WHERE id=?",id);
        var d=lockDevice(Db.number(original,"device_id")); user.manage(Db.number(d,"lab_id"));
        var m=db.one("SELECT * FROM maintenance_order WHERE id=? FOR UPDATE",id);
        if(in.action().equals("start")) { requireStatus(m.get("status").toString(),"OPEN");db.jdbc.update("UPDATE maintenance_order SET status='IN_PROGRESS' WHERE id=?",id); }
        else if(in.action().equals("complete")) {
            requireStatus(m.get("status").toString(),"IN_PROGRESS");
            if(in.note()==null||in.note().isBlank()) throw new ApiException(400,"请填写维修结果");
            var report=new LinkedHashMap<String,Object>(); report.put("type","MAINTENANCE");report.put("deviceId",d.get("id"));report.put("orderId",id);report.put("technician",user.name());report.put("resolution",in.note());report.put("checks",in.checks()==null?List.of():in.checks());
            String reportId=reports.enqueue(report);
            db.jdbc.update("UPDATE maintenance_order SET status='COMPLETED',completed_at=?,resolution=?,report_id=? WHERE id=?",Db.now(),in.note(),reportId,id);
            db.jdbc.update("UPDATE equipment SET status='AVAILABLE' WHERE id=?",d.get("id"));
        } else throw new ApiException(400,"不支持的操作");
        activity(user,(in.action().equals("start")?"开始检修":"完成维修")+" · "+d.get("name"),"maintenance"); return db.one("SELECT * FROM maintenance_order WHERE id=?",id);
    }
    public Map<String,Object> dashboard(Auth.User user) {
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("totalDevices",db.count("SELECT COUNT(*) FROM equipment"));result.put("availableDevices",db.count("SELECT COUNT(*) FROM equipment WHERE status='AVAILABLE'"));
        var args=new ArrayList<Object>();String scope=scope(user,args,"r");
        result.put("pendingReservations",db.count("SELECT COUNT(*) FROM reservation_all r JOIN equipment d ON d.id=r.device_id WHERE r.status='PENDING'"+scope,args.toArray()));
        result.put("activeLoans",loans(user).size()); result.put("maintenanceDevices",db.count("SELECT COUNT(*) FROM equipment WHERE status='MAINTENANCE'"));
        result.put("recentActivity",user.staff()?db.rows("SELECT a.*,u.name actor_name FROM activity a LEFT JOIN app_user u ON u.id=a.actor_id ORDER BY a.id DESC LIMIT 6"):db.rows("SELECT a.*,u.name actor_name FROM activity a LEFT JOIN app_user u ON u.id=a.actor_id WHERE a.actor_id=? ORDER BY a.id DESC LIMIT 6",user.id()));
        result.put("loans",loans(user)); return result;
    }
    public Map<String,Object> stats(Auth.User user) {
        user.requireStaff(); var args=new ArrayList<Object>();String filter="";
        if(!user.admin()) { filter=" AND d.lab_id=?";args.add(user.labId()); }
        var crossArgs=new ArrayList<Object>();crossArgs.add(Db.now().toLocalDate().withDayOfMonth(1).minusMonths(5).atStartOfDay());crossArgs.addAll(args);
        return Map.of("categories",db.rows("SELECT c.name category_name,COUNT(*) count FROM equipment d JOIN category c ON c.id=d.category_id WHERE 1=1"+filter+" GROUP BY c.name ORDER BY count DESC",args.toArray()),
            "monthly",db.rows("SELECT YEAR(l.borrowed_at) yr,MONTH(l.borrowed_at) mo,c.name category_name,COUNT(*) count FROM loan l JOIN equipment d ON d.id=l.device_id JOIN category c ON c.id=d.category_id WHERE l.borrowed_at>=?"+filter+" GROUP BY YEAR(l.borrowed_at),MONTH(l.borrowed_at),c.name ORDER BY yr,mo",crossArgs.toArray()),
            "faults",db.rows("SELECT lab.name lab_name,m.fault_type,COUNT(*) count FROM maintenance_order m JOIN equipment d ON d.id=m.device_id JOIN laboratory lab ON lab.id=d.lab_id WHERE 1=1"+filter+" GROUP BY lab.name,m.fault_type",args.toArray()),
            "usage",db.rows("SELECT d.name,COUNT(l.id) count FROM equipment d LEFT JOIN loan l ON l.device_id=d.id WHERE 1=1"+filter+" GROUP BY d.id,d.name ORDER BY count DESC LIMIT 6",args.toArray()),
            "shards",List.of(Map.of("name","reservation_0","count",db.count("SELECT COUNT(*) FROM reservation_0")),Map.of("name","reservation_1","count",db.count("SELECT COUNT(*) FROM reservation_1")),Map.of("name","reservation_2","count",db.count("SELECT COUNT(*) FROM reservation_2")),Map.of("name","reservation_3","count",db.count("SELECT COUNT(*) FROM reservation_3"))));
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
        String username = input.username().strip();
        String passwordHash = auth.hashPassword(input.password());
        long id;
        try {
            id = db.insert("""
                INSERT INTO app_user(username,name,password_hash,managed_lab_id)
                VALUES(?,?,?,?)
                """, username, input.name().strip(), passwordHash, input.labId());
        } catch (DuplicateKeyException e) {
            throw new ApiException(409, "该账号已存在");
        }
        insertRoles(id, roles);
        activity(actor, "新建成员 · " + username, "user");
        return auth.byId(id);
    }

    @Transactional public void roles(long id,RolesInput in,Auth.User user) {
        user.requireAdmin(); var roles=validateRoles(in.roles(),in.labId());
        if(id==user.id()&&!roles.contains("ADMIN")) throw new ApiException(400,"请由另一位系统管理员调整您的管理员角色");
        db.one("SELECT id FROM app_user WHERE id=? FOR UPDATE",id);
        db.jdbc.update("UPDATE app_user SET managed_lab_id=? WHERE id=?",in.labId(),id);db.jdbc.update("DELETE FROM user_role WHERE user_id=?",id);
        insertRoles(id,roles);activity(user,"更新用户角色","user");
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

    public void activity(Auth.User user,String message,String kind) { db.jdbc.update("INSERT INTO activity(actor_id,message,kind,created_at) VALUES(?,?,?,?)",user.id(),message,kind,Db.now()); }
}
