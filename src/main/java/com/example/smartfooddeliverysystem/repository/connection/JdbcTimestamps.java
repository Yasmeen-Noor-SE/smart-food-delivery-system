package com.example.smartfooddeliverysystem.repository.connection;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Calendar;
import java.util.TimeZone;

public final class JdbcTimestamps {
    private JdbcTimestamps() { }
    public static Instant readInstant(ResultSet rows, String column) throws SQLException {
        Timestamp value = rows.getTimestamp(column, Calendar.getInstance(TimeZone.getTimeZone("UTC")));
        return value == null ? null : value.toInstant();
    }
}
