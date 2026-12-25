package com.labflow.reservation;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.device.DeviceService;
import com.labflow.error.ApiException;
import com.labflow.loan.LoanService;
import com.labflow.overview.ActivityLog;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

@Service
public class ReservationService {
    private final Db db;
    private final DeviceService devices;
    private final LoanService loans;
    private final ActivityLog activity;

    public ReservationService(Db db, DeviceService devices, LoanService loans, ActivityLog activity) {
        this.db = db;
        this.devices = devices;
        this.loans = loans;
        this.activity = activity;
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
        String from=" FROM ("+candidates+") r JOIN equipment d ON d.id=r.device_id JOIN app_user u ON u.id=r.user_id JOIN laboratory lab ON lab.id=d.lab_id LEFT JOIN loan l ON l.reservation_id=r.id";
        queryArgs.add(size);queryArgs.add(offset);
        return Map.of("items",db.rows("SELECT r.*,l.due_at,d.name device_name,d.image_url,d.code device_code,d.lab_id,u.name user_name,lab.name lab_name"+from+" ORDER BY r.created_at DESC,r.id DESC LIMIT ? OFFSET ?",queryArgs.toArray()),"total",total,"page",page,"size",size);
    }
    @Transactional public Map<String,Object> reserve(ReservationInput in,Auth.User user) {
        return submitReservation(in,user,devices.lockDevice(in.deviceId()));
    }

    @Transactional
    public Map<String,Object> changeDue(long id, java.time.LocalDateTime due, Auth.User user) {
        long deviceId=Db.number(reservation(id),"device_id");
        devices.lockDevice(deviceId);
        String table=Db.shard(id);
        var current=db.one("SELECT * FROM "+table+" WHERE id=? FOR UPDATE",id);
        if (Db.number(current,"user_id")!=user.id()) throw new ApiException(403,"只能修改本人借用的归还时间");
        ReservationState.requireStatus(current.get("status").toString(),"BORROWED");
        var start=Db.time(current,"start_at");
        var now=Db.now();
        if (!Db.time(current,"end_at").isAfter(now)) throw new ApiException(409,"已到期，请联系所属实验室管理员确认归还");
        if (!due.isAfter(now) || !due.isAfter(start) || due.isAfter(start.plusDays(7)) || due.getNano()!=0)
            throw new ApiException(400,"应还时间应晚于当前和开始时间，总预约时长最多 7 天");
        if (db.count("""
                SELECT COUNT(*) FROM %s
                WHERE device_id=? AND id<>? AND start_at<? AND end_at>?
                  AND (status IN ('APPROVED','BORROWED') OR (user_id=? AND status='PENDING'))
                """.formatted(table),deviceId,id,due,start,user.id())>0) throw new ApiException(409,"与其他预约冲突");
        if (db.jdbc.update("UPDATE loan SET due_at=? WHERE reservation_id=? AND returned_at IS NULL AND due_at>?",due,id,now)!=1)
            throw new ApiException(409,"借用已结束或已逾期");
        db.jdbc.update("UPDATE "+table+" SET end_at=?,updated_at=? WHERE id=?",due,now,id);
        return reservation(id);
    }

    @Transactional
    public Map<String,Object> reschedule(long id, ReservationInput in, Auth.User user) {
        var device=devices.lockDevice(in.deviceId());
        var old=db.one("SELECT * FROM "+Db.shard(id)+" WHERE id=? FOR UPDATE",id);
        if (Db.number(old,"user_id")!=user.id() || Db.number(old,"device_id")!=in.deviceId())
            throw new ApiException(403,"只能修改本人的原设备预约");
        if (!java.util.Set.of("PENDING","APPROVED","RESCHEDULE_REQUIRED").contains(old.get("status")))
            throw new ApiException(409,"当前状态不允许改约");
        if (!"RESCHEDULE_REQUIRED".equals(old.get("status"))
                && Db.time(old,"start_at").equals(in.startAt()) && Db.time(old,"end_at").equals(in.endAt()))
            throw new ApiException(409,"预约时段未变化，请选择新的时段");
        db.jdbc.update("UPDATE "+Db.shard(id)+" SET status='CANCELLED',updated_at=? WHERE id=?",Db.now(),id);
        return submitReservation(in,user,device);
    }

    static void validateReservationTimes(ReservationInput in) {
        if (in.startAt().getNano()!=0 || in.endAt().getNano()!=0)
            throw new ApiException(400,"预约时间精度须为整秒");
        if(in.startAt().isBefore(Db.now())||!in.endAt().isAfter(in.startAt())||Duration.between(in.startAt(),in.endAt()).compareTo(Duration.ofDays(7))>0) throw new ApiException(400,"请选择未来的预约时间，单次预约最长 7 天");
    }

    // 调用方已在同一事务中锁定设备。按设备定位分表，首尾相接的两个时段不重叠。
    private void requireNoDuplicate(ReservationInput in, Auth.User user) {
        var conflicts = db.rows("""
            SELECT id FROM %s
            WHERE device_id=? AND user_id=? AND status IN ('PENDING','APPROVED','BORROWED')
              AND start_at<? AND end_at>?
            LIMIT 1
            """.formatted(Db.shard(in.deviceId())), in.deviceId(), user.id(), in.endAt(), in.startAt());
        if (!conflicts.isEmpty()) {
            throw new ApiException(409, "你在该时段已有这台设备的预约，请勿重复预约。请在“我的预约”中查看或改约。");
        }
    }

    Map<String,Object> submitReservation(ReservationInput in,Auth.User user,Map<String,Object> device) {
        validateReservationTimes(in);
        if(device.get("status").equals("MAINTENANCE")) throw new ApiException(409,"设备正在维修，暂时不能预约");
        if(loans.hasOverdue(user.id())) throw new ApiException(409,"请先归还逾期设备，再提交新预约");
        requireNoDuplicate(in, user);
        long id=db.nextReservationId(in.deviceId());
        db.jdbc.update("INSERT INTO "+Db.shard(id)+"(id,device_id,user_id,start_at,end_at,purpose,status,created_at,updated_at) VALUES(?,?,?,?,?,?,'PENDING',?,?)",id,in.deviceId(),user.id(),in.startAt(),in.endAt(),in.purpose(),Db.now(),Db.now());
        activity.record(user,"申请预约 · "+device.get("name"),"reservation"); return reservation(id);
    }
    public Map<String,Object> reservation(long id) { return db.one("SELECT * FROM "+Db.shard(id)+" WHERE id=?",id); }
}
