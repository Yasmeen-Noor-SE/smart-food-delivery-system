package com.example.smartfooddeliverysystem.repository.connection;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class DatabaseConnectionManager {

    private static DatabaseConnectionManager instance;
    private HikariDataSource dataSource;

    private DatabaseConnectionManager() { }

    public static synchronized DatabaseConnectionManager getInstance() {
        if (instance == null) instance = new DatabaseConnectionManager();
        return instance;
    }

    public synchronized HikariDataSource getDataSource() {
        if (dataSource != null) return dataSource;
        Properties props = loadProperties();

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(props.getProperty("db.url"));
        config.setUsername(props.getProperty("db.username"));
        config.setPassword(props.getProperty("db.password"));
        config.setConnectionInitSql("SET TIME ZONE 'UTC'");

        dataSource = new HikariDataSource(config);
        return dataSource;
    }

    private static Properties loadProperties() {
        return loadProperties(DatabaseConnectionManager.class.getClassLoader()
                .getResourceAsStream("application.properties"));
    }

    static Properties loadProperties(InputStream configuration) {
        Properties props = new Properties();
        try (InputStream input = configuration) {

            if (input == null) {
                throw new RuntimeException("application.properties not found. " +
                        "Copy application.properties.example, rename it, and fill in your credentials.");
            }
            props.load(input);

        } catch (IOException e) {
            throw new RuntimeException("Failed to load application.properties", e);
        }
        return props;
    }

}
