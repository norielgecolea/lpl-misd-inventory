package org.lpu.nors.codes.asset.notification.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.notification.dto.NotificationDtos.NotificationResponse;
import org.lpu.nors.codes.asset.notification.dto.NotificationDtos.ScanResponse;
import org.lpu.nors.codes.asset.notification.dto.NotificationDtos.SettingsRequest;
import org.lpu.nors.codes.asset.notification.dto.NotificationDtos.SettingsResponse;
import org.lpu.nors.codes.asset.notification.dto.NotificationDtos.UnreadCountResponse;
import org.lpu.nors.codes.asset.notification.service.NotificationService;
import org.lpu.nors.codes.asset.security.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<NotificationResponse> list() {
        return notificationService.list(CurrentUser.require());
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unread() {
        return new UnreadCountResponse(notificationService.unread(CurrentUser.require()));
    }

    @PostMapping("/{id}/read")
    public NotificationResponse markRead(@PathVariable UUID id) {
        return notificationService.markRead(id, CurrentUser.require());
    }

    @PostMapping("/read-all")
    public UnreadCountResponse markAllRead() {
        notificationService.markAllRead(CurrentUser.require());
        return new UnreadCountResponse(0);
    }

    @PostMapping("/scan")
    public ScanResponse scan() {
        return new ScanResponse(notificationService.scan());
    }

    @GetMapping("/settings")
    public SettingsResponse settings() {
        return notificationService.settings();
    }

    @PutMapping("/settings")
    public SettingsResponse updateSettings(@Valid @RequestBody SettingsRequest request) {
        return notificationService.updateSettings(request, CurrentUser.require());
    }
}
