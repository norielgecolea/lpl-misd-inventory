package org.lpu.nors.codes.asset.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_settings")
public class NotificationSettings {

    @Id
    private UUID id;

    @Column(name = "eol_lead_days", nullable = false, length = 80)
    private String eolLeadDays;

    @Column(name = "warranty_lead_days", nullable = false, length = 80)
    private String warrantyLeadDays;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public String getEolLeadDays() {
        return eolLeadDays;
    }

    public void setEolLeadDays(String eolLeadDays) {
        this.eolLeadDays = eolLeadDays;
    }

    public String getWarrantyLeadDays() {
        return warrantyLeadDays;
    }

    public void setWarrantyLeadDays(String warrantyLeadDays) {
        this.warrantyLeadDays = warrantyLeadDays;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
