package com.labflow.database;

import com.labflow.auth.Auth;
import java.util.List;

public final class EquipmentRecordScope {
    private EquipmentRecordScope() {}

    public static String forUser(Auth.User user, List<Object> parameters, String recordAlias) {
        if (user.admin()) return "";
        if (user.staff()) {
            parameters.add(user.labId());
            return " AND d.lab_id=?";
        }
        parameters.add(user.id());
        return " AND " + recordAlias + ".user_id=?";
    }
}
