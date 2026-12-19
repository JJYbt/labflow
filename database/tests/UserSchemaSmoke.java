import org.h2.tools.RunScript;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class UserSchemaSmoke {
    public static void main(String[] args) throws Exception {
        Path schema = Path.of("database", "00-users-and-labs.sql");
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:permissions;MODE=MySQL");
             var reader = Files.newBufferedReader(schema);
             Statement statement = connection.createStatement()) {
            RunScript.execute(connection, reader);
            statement.executeUpdate("INSERT INTO laboratory VALUES (1, 'Teaching lab', 'Room 101')");
            statement.executeUpdate("INSERT INTO sys_role VALUES ('STUDENT', 'Student'), ('LAB_ADMIN', 'Lab admin')");
            statement.executeUpdate("""
                INSERT INTO app_user (id, username, name, password_hash, managed_lab_id)
                VALUES (1, 'one', 'One', 'test-fixture', 1),
                       (2, 'two', 'Two', 'test-fixture', NULL),
                       (3, 'three', 'Three', 'test-fixture', 1)
                """);
            statement.executeUpdate("""
                INSERT INTO user_role VALUES (1, 'STUDENT'), (1, 'LAB_ADMIN'), (2, 'STUDENT'), (3, 'LAB_ADMIN')
                """);

            expectCount(statement, "SELECT COUNT(*) FROM user_role WHERE user_id = 1", 2, "multiple roles");
            expectCount(statement, "SELECT COUNT(*) FROM user_role WHERE role_code = 'STUDENT'", 2, "shared role");
            expectCount(statement, "SELECT COUNT(*) FROM app_user WHERE managed_lab_id = 1", 2, "shared lab");
            expectCount(statement, "SELECT COUNT(*) FROM app_user WHERE managed_lab_id IS NULL", 1, "optional lab");
            expectSqlState(statement, """
                INSERT INTO app_user (username, name, password_hash) VALUES ('one', 'Duplicate', 'test-fixture')
                """, "23505", "duplicate username");
            expectSqlState(statement, "INSERT INTO user_role VALUES (1, 'STUDENT')", "23505", "duplicate role assignment");
            expectSqlState(statement, """
                INSERT INTO app_user (username, name, password_hash, managed_lab_id)
                VALUES ('orphan', 'Orphan', 'test-fixture', 999)
                """, "23506", "unknown lab");
            expectSqlState(statement, "INSERT INTO user_role VALUES (999, 'STUDENT')", "23506", "unknown user");
            expectSqlState(statement, "INSERT INTO user_role VALUES (1, 'MISSING')", "23506", "unknown role");
        }
        System.out.println("PASS: all 9 user and role schema checks");
    }

    private static void expectCount(Statement statement, String sql, int expected, String scenario) throws SQLException {
        try (var result = statement.executeQuery(sql)) {
            if (!result.next() || result.getInt(1) != expected) {
                throw new AssertionError("Unexpected row count for " + scenario);
            }
        }
    }

    private static void expectSqlState(Statement statement, String sql, String expected, String scenario) throws SQLException {
        try {
            statement.executeUpdate(sql);
        } catch (SQLException error) {
            if (!expected.equals(error.getSQLState())) {
                throw new AssertionError("Unexpected SQL state for " + scenario + ": " + error.getSQLState(), error);
            }
            return;
        }
        throw new AssertionError("Database accepted invalid input for " + scenario);
    }
}
