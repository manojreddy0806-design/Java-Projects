package com.manoj.monthend;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Runs the .sql files. PL/SQL is full of semicolons, so statements are separated the way Oracle's
 * own SQL*Plus does it: by a line that holds only a slash.
 */
class SqlScript {
    static void runResource(Connection connection, String name) throws SQLException, IOException {
        try (InputStream in = SqlScript.class.getResourceAsStream(name)) {
            run(connection, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    static void run(Connection connection, String script) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.setEscapeProcessing(false); // leaves :NEW and :OLD in the triggers alone
            for (String sql : script.split("(?m)^/\\s*$")) {
                if (!sql.isBlank()) statement.execute(sql.strip());
            }
        }
        failOnCompileErrors(connection);
    }

    /** Oracle saves a package that does not compile without failing the call, so this has to be asked for. */
    private static void failOnCompileErrors(Connection connection) throws SQLException {
        StringBuilder errors = new StringBuilder();
        try (Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery("""
                     SELECT name, type, line, text FROM user_errors
                     WHERE attribute = 'ERROR' ORDER BY name, type, sequence""")) {
            while (row.next()) {
                errors.append("%n%s %s line %d: %s".formatted(
                        row.getString("type"), row.getString("name"), row.getInt("line"), row.getString("text").strip()));
            }
        }
        if (!errors.isEmpty()) throw new IllegalStateException("PL/SQL did not compile:" + errors);
    }
}
