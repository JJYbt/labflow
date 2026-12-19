package com.labflow.statistics;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class StatisticsService {
    private final Db db;

    public StatisticsService(Db db) {
        this.db = db;
    }

    public List<Map<String,Object>> month(Auth.User user, java.time.YearMonth month) {
        user.requireStaff();
        var args=new ArrayList<Object>();
        args.add(month.atDay(1).atStartOfDay());
        args.add(month.plusMonths(1).atDay(1).atStartOfDay());
        if (!user.admin()) args.add(user.labId());
        return db.rows("""
            SELECT d.name,d.code,c.name category_name,u.name borrower,l.borrowed_at,l.due_at,l.returned_at
            FROM loan l JOIN equipment d ON d.id=l.device_id
            JOIN category c ON c.id=d.category_id JOIN app_user u ON u.id=l.user_id
            WHERE l.borrowed_at>=? AND l.borrowed_at<?
            """ + (user.admin() ? "" : " AND d.lab_id=?") + " ORDER BY l.borrowed_at DESC", args.toArray());
    }

    public Map<String,Object> stats(Auth.User user) {
        user.requireStaff(); var args=new ArrayList<Object>();String filter="";
        if(!user.admin()) { filter=" AND d.lab_id=?";args.add(user.labId()); }
        var crossArgs=new ArrayList<Object>();crossArgs.add(Db.now().toLocalDate().withDayOfMonth(1).minusMonths(5).atStartOfDay());crossArgs.addAll(args);
        return Map.of("categories",db.rows("SELECT c.name category_name,COUNT(*) count FROM equipment d JOIN category c ON c.id=d.category_id WHERE 1=1"+filter+" GROUP BY c.name ORDER BY count DESC",args.toArray()),
            "monthly",db.rows("""
                SELECT YEAR(l.borrowed_at) yr, MONTH(l.borrowed_at) mo,
                       c.name category_name, COUNT(*) count
                FROM loan l JOIN equipment d ON d.id=l.device_id JOIN category c ON c.id=d.category_id
                WHERE l.borrowed_at>=?
                """ + filter + " GROUP BY yr,mo,c.name ORDER BY yr,mo", crossArgs.toArray()),
            "faults",db.rows("SELECT lab.name lab_name,m.fault_type,COUNT(*) count FROM maintenance_order m JOIN equipment d ON d.id=m.device_id JOIN laboratory lab ON lab.id=d.lab_id WHERE 1=1"+filter+" GROUP BY lab.name,m.fault_type",args.toArray()),
            "usage",db.rows("SELECT d.name,COUNT(l.id) count FROM equipment d LEFT JOIN loan l ON l.device_id=d.id WHERE 1=1"+filter+" GROUP BY d.id,d.name ORDER BY count DESC LIMIT 6",args.toArray()),
            "shards",List.of(Map.of("name","reservation_0","count",db.count("SELECT COUNT(*) FROM reservation_0")),Map.of("name","reservation_1","count",db.count("SELECT COUNT(*) FROM reservation_1")),Map.of("name","reservation_2","count",db.count("SELECT COUNT(*) FROM reservation_2")),Map.of("name","reservation_3","count",db.count("SELECT COUNT(*) FROM reservation_3"))));
    }
}
