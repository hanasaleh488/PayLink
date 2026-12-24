package com.paylink.settings;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.audit.AuditService;

/** Reads limits and rules from the database, so a change needs no redeployment (FR-24). */
@Service
public class SettingsService {

    private final SystemSettingRepository repository;
    private final AuditService auditService;
    private final Clock clock;

    public SettingsService(SystemSettingRepository repository, AuditService auditService, Clock clock) {
        this.repository = repository;
        this.auditService = auditService;
        this.clock = clock;
    }

    public String getText(SettingKey key) {
        return repository.findById(key.key())
                .map(SystemSetting::getSettingValue)
                .orElseThrow(() -> new IllegalStateException("Missing setting " + key.key()));
    }

    public BigDecimal getDecimal(SettingKey key) {
        return new BigDecimal(getText(key));
    }

    public int getInt(SettingKey key) {
        return Integer.parseInt(getText(key));
    }

    public List<Duration> getMinutesList(SettingKey key) {
        return Arrays.stream(getText(key).split(","))
                .map(minutes -> Duration.ofMinutes(Long.parseLong(minutes)))
                .toList();
    }

    public List<SystemSetting> getAll() {
        return repository.findAll();
    }

    @Transactional
    public SystemSetting update(String keyText, String value, String admin) {
        SettingKey key;
        try {
            key = SettingKey.fromKey(keyText);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ex.getMessage());
        }
        if (!key.accepts(value)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid value for " + key.key());
        }

        SystemSetting setting = repository.findById(key.key()).orElseThrow();
        String oldValue = setting.getSettingValue();
        setting.change(value, admin, clock.instant());
        auditService.recordAction(admin, "SETTING_CHANGED", "SETTING", key.key(), oldValue + " -> " + value);
        return repository.save(setting);
    }
}
