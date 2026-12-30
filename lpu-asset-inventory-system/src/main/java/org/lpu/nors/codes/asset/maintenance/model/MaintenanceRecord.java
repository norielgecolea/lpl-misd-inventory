package org.lpu.nors.codes.asset.maintenance.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import org.lpu.nors.codes.asset.common.TimestampedEntity;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;

@Entity
@Table(name = "maintenance_records")
public class MaintenanceRecord extends TimestampedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private Asset asset;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaintenanceKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaintenanceStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", nullable = false, length = 20)
    private AssetStatus previousStatus;

    @Column(nullable = false, length = 300)
    private String summary;

    @Column(length = 150)
    private String vendor;

    @Column(precision = 12, scale = 2)
    private BigDecimal cost;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opened_by", nullable = false)
    private UserAccount openedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "closed_by")
    private UserAccount closedBy;

    public Asset getAsset() {
        return asset;
    }

    public void setAsset(Asset asset) {
        this.asset = asset;
    }

    public MaintenanceKind getKind() {
        return kind;
    }

    public void setKind(MaintenanceKind kind) {
        this.kind = kind;
    }

    public MaintenanceStatus getStatus() {
        return status;
    }

    public void setStatus(MaintenanceStatus status) {
        this.status = status;
    }

    public AssetStatus getPreviousStatus() {
        return previousStatus;
    }

    public void setPreviousStatus(AssetStatus previousStatus) {
        this.previousStatus = previousStatus;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getVendor() {
        return vendor;
    }

    public void setVendor(String vendor) {
        this.vendor = vendor;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public void setCost(BigDecimal cost) {
        this.cost = cost;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getOpenedAt() {
        return openedAt;
    }

    public void setOpenedAt(Instant openedAt) {
        this.openedAt = openedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(Instant closedAt) {
        this.closedAt = closedAt;
    }

    public UserAccount getOpenedBy() {
        return openedBy;
    }

    public void setOpenedBy(UserAccount openedBy) {
        this.openedBy = openedBy;
    }

    public UserAccount getClosedBy() {
        return closedBy;
    }

    public void setClosedBy(UserAccount closedBy) {
        this.closedBy = closedBy;
    }
}
