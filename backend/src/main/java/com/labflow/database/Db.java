package com.labflow.database;

import com.labflow.error.ApiException;

import java.sql.Statement;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

/** 所有业务查询均为手写、参数化 SQL；分表名只能由固定路由生成。 */
@Component
public class Db {
    public final JdbcTemplate jdbc;
    public Db(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public static LocalDateTime now() { return LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0); }
    public static String shard(long reservationId) { return "reservation_" + Math.floorMod(reservationId, 4); }
    public long nextReservationId(long deviceId) { return insert("INSERT INTO id_sequence(marker) VALUES (?)", "reservation") * 4 + Math.floorMod(deviceId,4); }
    public long insert(String sql, Object... args) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                statement.setObject(i + 1, args[i]);
            }
            return statement;
        }, keys);
        return Objects.requireNonNull(keys.getKey()).longValue();
    }
    public List<Map<String,Object>> rows(String sql, Object... args) {
        return jdbc.query(sql, (rs, i) -> {
            Map<String,Object> row = new LinkedHashMap<>();
            for(int n=1;n<=rs.getMetaData().getColumnCount();n++) {
                Object value = rs.getObject(n);
                if (value instanceof Timestamp) value = rs.getObject(n, LocalDateTime.class);
                if (value instanceof LocalDateTime time) value = time.toString();
                row.put(rs.getMetaData().getColumnLabel(n).toLowerCase(Locale.ROOT), value);
            }
            return row;
        },args);
    }
    public Map<String,Object> one(String sql,Object...args) {
        var list=rows(sql,args); if(list.isEmpty()) throw new ApiException(404,"记录不存在"); return list.getFirst();
    }
    public long count(String sql,Object...args) { return Objects.requireNonNull(jdbc.queryForObject(sql,Long.class,args)); }
    public static long number(Map<String,Object> row,String key) { return ((Number)row.get(key)).longValue(); }
    public static LocalDateTime time(Map<String,Object> row,String key) { return LocalDateTime.parse(row.get(key).toString()); }
}
