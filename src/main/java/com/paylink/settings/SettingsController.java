package com.paylink.settings;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

@RestController
@RequestMapping("/api/admin/settings")
public class SettingsController {

    public record UpdateSettingRequest(@NotBlank String value) {
    }

    private final SettingsService settingsService;

    public SettingsController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public List<SystemSetting> getSettings() {
        return settingsService.getAll();
    }

    @PutMapping("/{key}")
    public SystemSetting updateSetting(
            @PathVariable("key") String key,
            @Valid @RequestBody UpdateSettingRequest request,
            Authentication authentication) {
        return settingsService.update(key, request.value(), authentication.getName());
    }
}
