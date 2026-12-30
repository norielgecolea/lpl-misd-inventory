package org.lpu.nors.codes.asset.notification.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.UUID;
import org.lpu.nors.codes.asset.notification.model.Notification;
import org.lpu.nors.codes.asset.notification.model.NotificationSettings;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(
            UUID id,
            UUID assetId,
            String assetTag,
            String noticeType,
            int thresholdDays,
            String title,
            String body,
            Instant readAt,
            Instant createdAt
    ) {
        public static NotificationResponse from(Notification notification) {
            return new NotificationResponse(
                    notification.getId(),
                    notification.getAsset() == null ? null : notification.getAsset().getId(),
                    notification.getAsset() == null ? null : notification.getAsset().getAssetTag(),
                    notification.getNoticeType(),
                    notification.getThresholdDays(),
                    notification.getTitle(),
                    notification.getBody(),
                    notification.getReadAt(),
                    notification.getCreatedAt()
            );
        }
    }

    public record UnreadCountResponse(long unread) {
    }

    public record ScanResponse(int created) {
    }

    public record SettingsRequest(
            @NotBlank String eolLeadDays,
            @NotBlank String warrantyLeadDays
    ) {
    }

    public record SettingsResponse(String eolLeadDays, String warrantyLeadDays) {
        public static SettingsResponse from(NotificationSettings settings) {
            return new SettingsResponse(settings.getEolLeadDays(), settings.getWarrantyLeadDays());
        }
    }
}
