package com.paylink.settings;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "system_settings")
public class SystemSetting {

    @Id
    @Column(length = 60)
    private String settingKey;

    @Column(nullable = false, length = 200)
    private String settingValue;

    @Column(nullable = false)
    private Instant updatedAt;

    @Column(nullable = false, length = 150)
    private String updatedBy;

    protected SystemSetting() {
    }

    public void change(String value, String admin, Instant now) {
        this.settingValue = value;
        this.updatedBy = admin;
        this.updatedAt = now;
    }

    public String getSettingKey() {
        return settingKey;
    }

    public String getSettingValue() {
        return settingValue;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }
}
