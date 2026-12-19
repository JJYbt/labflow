package com.labflow.integration;

import java.sql.Connection;
import java.sql.SQLException;
import org.h2.api.Trigger;

/** Mirrors the MySQL AFTER UPDATE triggers for the in-memory test schema. */
public class AuditTrigger implements Trigger {
    @Override
    public void fire(Connection connection, Object[] before, Object[] after) throws SQLException {
        int status = 6;
        if (before[status].equals(after[status])) return;
        try (var statement = connection.prepareStatement("""
            INSERT INTO state_audit(reservation_id,old_status,new_status,created_at)
            VALUES(?,?,?,CURRENT_TIMESTAMP)
            """)) {
            statement.setObject(1, after[0]);
            statement.setObject(2, before[status]);
            statement.setObject(3, after[status]);
            statement.executeUpdate();
        }
    }
}
