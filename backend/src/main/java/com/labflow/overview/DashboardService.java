package com.labflow.overview;

import com.labflow.auth.Auth;
import com.labflow.database.Db;
import com.labflow.database.EquipmentRecordScope;
import com.labflow.loan.LoanService;
import java.util.ArrayList;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {
    private final Db db;
    private final LoanService loans;
    private final ActivityLog activity;

    public DashboardService(Db db, LoanService loans, ActivityLog activity) {
        this.db = db;
        this.loans = loans;
        this.activity = activity;
    }

    Map<String, Object> dashboard(Auth.User user) {
        var parameters = new ArrayList<Object>();
        String scope = EquipmentRecordScope.forUser(user, parameters, "r");
        long pending = db.count("""
            SELECT COUNT(*) FROM reservation_all r JOIN equipment d ON d.id=r.device_id
            WHERE r.status='PENDING'
            """ + scope, parameters.toArray());
        var activeLoans = loans.active(user);
        var updates = db.rows("""
            SELECT r.id,r.status,r.updated_at,r.start_at,r.device_id,d.name,d.code,u.name borrower
            FROM reservation_all r JOIN equipment d ON d.id=r.device_id JOIN app_user u ON u.id=r.user_id
            WHERE r.updated_at>=?
            """ + scope + " ORDER BY r.updated_at DESC,r.id DESC LIMIT 100",
            java.util.stream.Stream.concat(java.util.stream.Stream.of(Db.now().minusDays(30)),parameters.stream()).toArray());
        var repairs = db.rows("""
            SELECT m.id,m.status,m.created_at,m.completed_at,d.name,d.code,u.name reporter
            FROM maintenance_order m JOIN equipment d ON d.id=m.device_id JOIN app_user u ON u.id=m.reporter_id
            WHERE 1=1
            """ + scope.replace("r.user_id","m.reporter_id")+" ORDER BY m.id DESC LIMIT 20", parameters.toArray());
        return Map.of(
            "updates",updates,"repairs",repairs,
            "totalDevices", db.count("SELECT COUNT(*) FROM equipment"),
            "availableDevices", db.count("SELECT COUNT(*) FROM equipment WHERE status='AVAILABLE'"),
            "pendingReservations", pending,
            "activeLoans", activeLoans.size(),
            "maintenanceDevices", db.count("SELECT COUNT(*) FROM equipment WHERE status='MAINTENANCE'"),
            "recentActivity", activity.recent(user),
            "loans", activeLoans
        );
    }
}
