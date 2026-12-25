package com.labflow.config;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class MetaController {
    private final String database;

    public MetaController(DataSource dataSource) throws SQLException {
        try (var connection = dataSource.getConnection()) {
            database = connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT);
        }
    }

    @GetMapping("/meta")
    Object meta() {
        return Map.of("name", "LabFlow", "version", "1.0.0",
            "database", database, "reports", database);
    }
}
