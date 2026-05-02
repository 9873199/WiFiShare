package com.wifishare.dao;

import com.wifishare.db.DBUtil;
import com.wifishare.model.WiFiConfig;
import com.wifishare.util.AESUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class WiFiConfigDao {

    private static final int MAX_HISTORY_COUNT = 10;

    public WiFiConfig save(WiFiConfig config) {
        String checkSQL = "SELECT id FROM wifi_config WHERE ssid = ?";
        String insertSQL = "INSERT INTO wifi_config (ssid, password, encryption_type, create_time, update_time) VALUES (?, ?, ?, ?, ?)";
        String updateSQL = "UPDATE wifi_config SET password = ?, encryption_type = ?, update_time = ? WHERE id = ?";

        try (Connection conn = DBUtil.getConnection()) {
            Long existingId = null;
            try (PreparedStatement checkStmt = conn.prepareStatement(checkSQL)) {
                checkStmt.setString(1, config.getSsid());
                ResultSet rs = checkStmt.executeQuery();
                if (rs.next()) {
                    existingId = rs.getLong("id");
                }
            }

            String encryptedPassword = AESUtil.encrypt(config.getPassword());
            LocalDateTime now = LocalDateTime.now();

            if (existingId != null) {
                try (PreparedStatement updateStmt = conn.prepareStatement(updateSQL)) {
                    updateStmt.setString(1, encryptedPassword);
                    updateStmt.setString(2, config.getEncryptionType());
                    updateStmt.setObject(3, now);
                    updateStmt.setLong(4, existingId);
                    updateStmt.executeUpdate();
                }
                config.setId(existingId);
                config.setUpdateTime(now);
            } else {
                try (PreparedStatement insertStmt = conn.prepareStatement(insertSQL, Statement.RETURN_GENERATED_KEYS)) {
                    insertStmt.setString(1, config.getSsid());
                    insertStmt.setString(2, encryptedPassword);
                    insertStmt.setString(3, config.getEncryptionType());
                    insertStmt.setObject(4, now);
                    insertStmt.setObject(5, now);
                    insertStmt.executeUpdate();

                    ResultSet generatedKeys = insertStmt.getGeneratedKeys();
                    if (generatedKeys.next()) {
                        config.setId(generatedKeys.getLong(1));
                    }
                    config.setCreateTime(now);
                    config.setUpdateTime(now);
                }

                cleanupOldRecords(conn);
            }

            return config;
        } catch (SQLException e) {
            throw new RuntimeException("保存 WiFi 配置失败", e);
        }
    }

    private void cleanupOldRecords(Connection conn) throws SQLException {
        String countSQL = "SELECT COUNT(*) FROM wifi_config";
        String deleteSQL = """
            DELETE FROM wifi_config 
            WHERE id NOT IN (
                SELECT id FROM wifi_config 
                ORDER BY update_time DESC 
                LIMIT ?
            )
            """;

        try (PreparedStatement countStmt = conn.prepareStatement(countSQL);
             ResultSet countRs = countStmt.executeQuery()) {
            
            if (countRs.next() && countRs.getInt(1) > MAX_HISTORY_COUNT) {
                try (PreparedStatement deleteStmt = conn.prepareStatement(deleteSQL)) {
                    deleteStmt.setInt(1, MAX_HISTORY_COUNT);
                    deleteStmt.executeUpdate();
                }
            }
        }
    }

    public List<WiFiConfig> findAll() {
        String sql = "SELECT * FROM wifi_config ORDER BY update_time DESC";
        List<WiFiConfig> configs = new ArrayList<>();

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                WiFiConfig config = mapToWiFiConfig(rs);
                configs.add(config);
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询 WiFi 配置列表失败", e);
        }

        return configs;
    }

    public WiFiConfig findById(Long id) {
        String sql = "SELECT * FROM wifi_config WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapToWiFiConfig(rs);
            }
        } catch (SQLException e) {
            throw new RuntimeException("根据 ID 查询 WiFi 配置失败", e);
        }

        return null;
    }

    public void deleteById(Long id) {
        String sql = "DELETE FROM wifi_config WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, id);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("删除 WiFi 配置失败", e);
        }
    }

    private WiFiConfig mapToWiFiConfig(ResultSet rs) throws SQLException {
        String encryptedPassword = rs.getString("password");
        String decryptedPassword = AESUtil.decrypt(encryptedPassword);

        return new WiFiConfig(
            rs.getLong("id"),
            rs.getString("ssid"),
            decryptedPassword,
            rs.getString("encryption_type"),
            rs.getObject("create_time", LocalDateTime.class),
            rs.getObject("update_time", LocalDateTime.class)
        );
    }

    public static void main(String[] args) {
        WiFiConfigDao dao = new WiFiConfigDao();

        WiFiConfig config1 = new WiFiConfig("测试WiFi1", "password123", "WPA");
        WiFiConfig config2 = new WiFiConfig("测试WiFi2", "test456", "WPA2");
        WiFiConfig config3 = new WiFiConfig("开放网络", "", "NONE");

        dao.save(config1);
        dao.save(config2);
        dao.save(config3);

        System.out.println("保存后的记录数: " + dao.findAll().size());

        List<WiFiConfig> all = dao.findAll();
        for (WiFiConfig c : all) {
            System.out.println(c);
        }

        if (!all.isEmpty()) {
            dao.deleteById(all.get(0).getId());
            System.out.println("删除后记录数: " + dao.findAll().size());
        }

        DBUtil.closeConnection();
    }
}
