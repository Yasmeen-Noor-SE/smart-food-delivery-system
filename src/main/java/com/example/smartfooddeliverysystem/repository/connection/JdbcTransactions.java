package com.example.smartfooddeliverysystem.repository.connection;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/** A local JDBC transaction; observer failures roll back the primary write too. */
public final class JdbcTransactions {
    private JdbcTransactions() { }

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
}
