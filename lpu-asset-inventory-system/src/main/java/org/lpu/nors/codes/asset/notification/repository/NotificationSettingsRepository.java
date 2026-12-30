package org.lpu.nors.codes.asset.notification.repository;

import java.util.UUID;
import org.lpu.nors.codes.asset.notification.model.NotificationSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationSettingsRepository extends JpaRepository<NotificationSettings, UUID> {
}
