package org.lpu.nors.codes.asset.notification.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.notification.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    @Query("""
            select n from Notification n
            left join fetch n.asset
            where n.recipient.id = :recipientId
            order by n.createdAt desc
            """)
    List<Notification> findForRecipient(@Param("recipientId") UUID recipientId);

    long countByRecipient_IdAndReadAtIsNull(UUID recipientId);

    Optional<Notification> findByIdAndRecipient_Id(UUID id, UUID recipientId);

    boolean existsByRecipient_IdAndAsset_IdAndNoticeTypeAndThresholdDays(
            UUID recipientId,
            UUID assetId,
            String noticeType,
            int thresholdDays
    );
}
