package com.wifishare.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DBUtil {

    private static final String DB_URL = "jdbc:h2:./data/wifishare;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE";
    private static final String DB_USER = "sa";
    private static final String DB_PASSWORD = "";

    private static Connection connection = null;

    public static Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            try {
                Class.forName("org.h2.Driver");
                connection = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
                createTables();
            } catch (ClassNotFoundException e) {
                throw new SQLException("H2 驱动加载失败", e);
            }
        }
        return connection;
    }

    private static void createTables() throws SQLException {
        String createTableSQL = """
            CREATE TABLE IF NOT EXISTS wifi_config (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                ssid VARCHAR(255) NOT NULL,
                password VARCHAR(512) NOT NULL,
                encryption_type VARCHAR(50) NOT NULL,
                create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            )
            """;
        
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(createTableSQL);
        }
    }

    public static void closeConnection() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        try {
            Connection conn = getConnection();
            System.out.println("数据库连接成功！");
            closeConnection();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
