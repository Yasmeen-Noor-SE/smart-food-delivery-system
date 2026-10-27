package com.example.smartfooddeliverysystem.repository.connection;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Calendar;
import java.util.TimeZone;


public final class JdbcSupport {
    private JdbcSupport() { }

    @FunctionalInterface
    public interface Work<T> { T execute(Connection connection) throws SQLException; }

    public static <T> T execute(DataSource source, String failureMessage, Work<T> work) {
        try (Connection connection = source.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.execute(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try { connection.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        } catch (SQLException e) { throw new RuntimeException(failureMessage, e); }
    }
    public static Instant readInstant(ResultSet rows, String column) throws SQLException {
        Timestamp value = rows.getTimestamp(column, Calendar.getInstance(TimeZone.getTimeZone("UTC")));
        return value == null ? null : value.toInstant();
    }
}
