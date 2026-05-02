package com.wifishare.model;

import java.time.LocalDateTime;

public class WiFiConfig {
    private Long id;
    private String ssid;
    private String password;
    private String encryptionType;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public WiFiConfig() {
    }

    public WiFiConfig(String ssid, String password, String encryptionType) {
        this.ssid = ssid;
        this.password = password;
        this.encryptionType = encryptionType;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    public WiFiConfig(Long id, String ssid, String password, String encryptionType,
                      LocalDateTime createTime, LocalDateTime updateTime) {
        this.id = id;
        this.ssid = ssid;
        this.password = password;
        this.encryptionType = encryptionType;
        this.createTime = createTime;
        this.updateTime = updateTime;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSsid() {
        return ssid;
    }

    public void setSsid(String ssid) {
        this.ssid = ssid;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getEncryptionType() {
        return encryptionType;
    }

    public void setEncryptionType(String encryptionType) {
        this.encryptionType = encryptionType;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    @Override
    public String toString() {
        return "WiFiConfig{" +
                "id=" + id +
                ", ssid='" + ssid + '\'' +
                ", encryptionType='" + encryptionType + '\'' +
                ", createTime=" + createTime +
                '}';
    }
}
