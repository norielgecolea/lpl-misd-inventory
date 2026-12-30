package org.lpu.nors.codes.asset.notification.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.identity.repository.UserAccountRepository;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.repository.AssetRepository;
import org.lpu.nors.codes.asset.inventory.service.EndOfLife;
import org.lpu.nors.codes.asset.notification.dto.NotificationDtos.NotificationResponse;
import org.lpu.nors.codes.asset.notification.dto.NotificationDtos.SettingsRequest;
import org.lpu.nors.codes.asset.notification.dto.NotificationDtos.SettingsResponse;
import org.lpu.nors.codes.asset.notification.model.Notification;
import org.lpu.nors.codes.asset.notification.model.NotificationSettings;
import org.lpu.nors.codes.asset.notification.repository.NotificationRepository;
import org.lpu.nors.codes.asset.notification.repository.NotificationSettingsRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationSettingsRepository settingsRepository;
    private final UserAccountRepository userAccountRepository;
    private final AssetRepository assetRepository;
    private final AuditService auditService;
    private final ZoneId zone;

    public NotificationService(
            NotificationRepository notificationRepository,
            NotificationSettingsRepository settingsRepository,
            UserAccountRepository userAccountRepository,
            AssetRepository assetRepository,
            AuditService auditService,
            @Value("${app.zone:Asia/Manila}") String zone
    ) {
        this.notificationRepository = notificationRepository;
        this.settingsRepository = settingsRepository;
        this.userAccountRepository = userAccountRepository;
        this.assetRepository = assetRepository;
        this.auditService = auditService;
        this.zone = ZoneId.of(zone);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(AuthenticatedUser actor) {
        return notificationRepository.findForRecipient(actor.getId()).stream().map(NotificationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public long unread(AuthenticatedUser actor) {
        return notificationRepository.countByRecipient_IdAndReadAtIsNull(actor.getId());
    }

    @Transactional
    public NotificationResponse markRead(UUID id, AuthenticatedUser actor) {
        Notification notification = notificationRepository.findByIdAndRecipient_Id(id, actor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification was not found"));
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notificationRepository.save(notification);
        }
        return NotificationResponse.from(notification);
    }

    @Transactional
    public void markAllRead(AuthenticatedUser actor) {
        for (Notification notification : notificationRepository.findForRecipient(actor.getId())) {
            if (notification.getReadAt() == null) {
                notification.setReadAt(Instant.now());
                notificationRepository.save(notification);
            }
        }
    }

    @Transactional(readOnly = true)
    public SettingsResponse settings() {
        return SettingsResponse.from(requireSettings());
    }

    @Transactional
    public SettingsResponse updateSettings(SettingsRequest request, AuthenticatedUser actor) {
        NotificationSettings settings = requireSettings();
        settings.setEolLeadDays(normalizeDays(request.eolLeadDays()));
        settings.setWarrantyLeadDays(normalizeDays(request.warrantyLeadDays()));
        settings.setUpdatedAt(Instant.now());
        settingsRepository.save(settings);
        auditService.record(actor, "UPDATE_NOTIFICATION_SETTINGS", "NOTIFICATION", settings.getId(),
                settings.getEolLeadDays() + " / " + settings.getWarrantyLeadDays());
        return SettingsResponse.from(settings);
    }

    @Transactional
    public int scan() {
        NotificationSettings settings = requireSettings();
        List<Integer> eolLeads = parseDays(settings.getEolLeadDays());
        List<Integer> warrantyLeads = parseDays(settings.getWarrantyLeadDays());
        List<UserAccount> recipients = userAccountRepository.findByActiveTrue();
        LocalDate today = LocalDate.now(zone);
        int created = 0;
        for (Asset asset : assetRepository.findActiveInventory(AssetStatus.DISPOSED)) {
            LocalDate eol = EndOfLife.date(asset);
            if (eol != null) {
                created += notifyWindow(recipients, asset, "EOL", eol, today, eolLeads,
                        asset.getAssetTag() + " is nearing end of life",
                        asset.getAssetTag() + " reaches end of life on " + eol + ".");
            }
            if (asset.getWarrantyEnd() != null) {
                created += notifyWindow(recipients, asset, "WARRANTY", asset.getWarrantyEnd(), today, warrantyLeads,
                        asset.getAssetTag() + " warranty is ending",
                        asset.getAssetTag() + " warranty ends on " + asset.getWarrantyEnd() + ".");
            }
        }
        return created;
    }

    private int notifyWindow(
            List<UserAccount> recipients,
            Asset asset,
            String type,
            LocalDate target,
            LocalDate today,
            List<Integer> leads,
            String title,
            String body
    ) {
        long days = ChronoUnit.DAYS.between(today, target);
        int created = 0;
        for (int lead : leads) {
            boolean due = lead == 0 ? days <= 0 : days <= lead && days >= 0;
            if (!due) {
                continue;
            }
            for (UserAccount recipient : recipients) {
                if (notificationRepository.existsByRecipient_IdAndAsset_IdAndNoticeTypeAndThresholdDays(
                        recipient.getId(), asset.getId(), type, lead)) {
                    continue;
                }
                Notification notification = new Notification();
                notification.setRecipient(recipient);
                notification.setAsset(asset);
                notification.setNoticeType(type);
                notification.setThresholdDays(lead);
                notification.setTitle(title);
                notification.setBody(days < 0 ? body + " This date has passed." : body);
                notificationRepository.save(notification);
                created++;
            }
        }
        return created;
    }

    private NotificationSettings requireSettings() {
        return settingsRepository.findAll().stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Notification settings are missing"));
    }

    static List<Integer> parseDays(String raw) {
        List<Integer> days = new ArrayList<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            days.add(Integer.parseInt(trimmed));
        }
        return days;
    }

    private static String normalizeDays(String raw) {
        List<Integer> days = parseDays(raw);
        if (days.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter at least one lead day");
        }
        return String.join(",", days.stream().map(String::valueOf).toList());
    }
}
