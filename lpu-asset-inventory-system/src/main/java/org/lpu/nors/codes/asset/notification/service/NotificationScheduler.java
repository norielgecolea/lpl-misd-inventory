package org.lpu.nors.codes.asset.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);

    private final NotificationService notificationService;

    public NotificationScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void scanOnStartup() {
        scan();
    }

    @Scheduled(cron = "0 0 6 * * *", zone = "Asia/Manila")
    public void scanDaily() {
        scan();
    }

    private void scan() {
        try {
            int created = notificationService.scan();
            log.info("Lifecycle notification scan created {} alerts", created);
        } catch (RuntimeException ex) {
            log.warn("Lifecycle notification scan failed: {}", ex.getMessage());
        }
    }
}
