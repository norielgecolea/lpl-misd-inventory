package org.lpu.nors.codes.asset.maintenance.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.lpu.nors.codes.asset.maintenance.model.MaintenanceKind;
import org.lpu.nors.codes.asset.maintenance.model.MaintenanceRecord;
import org.lpu.nors.codes.asset.maintenance.model.MaintenanceStatus;

public final class MaintenanceDtos {

    private MaintenanceDtos() {
    }

    public record MaintenanceRequest(
            @NotNull UUID assetId,
            @NotNull MaintenanceKind kind,
            @NotBlank @Size(max = 300) String summary,
            @Size(max = 150) String vendor,
            @DecimalMin("0.00") BigDecimal cost,
            @Size(max = 4000) String notes
    ) {
    }

    public record MaintenanceUpdateRequest(
            MaintenanceStatus status,
            @Size(max = 150) String vendor,
            @DecimalMin("0.00") BigDecimal cost,
            @Size(max = 4000) String notes
    ) {
    }

    public record MaintenanceResponse(
            UUID id,
            UUID assetId,
            String assetTag,
            MaintenanceKind kind,
            MaintenanceStatus status,
            String summary,
            String vendor,
            BigDecimal cost,
            String notes,
            Instant openedAt,
            Instant closedAt,
            String openedBy,
            String closedBy
    ) {
        public static MaintenanceResponse from(MaintenanceRecord record) {
            return new MaintenanceResponse(
                    record.getId(),
                    record.getAsset().getId(),
                    record.getAsset().getAssetTag(),
                    record.getKind(),
                    record.getStatus(),
                    record.getSummary(),
                    record.getVendor(),
                    record.getCost(),
                    record.getNotes(),
                    record.getOpenedAt(),
                    record.getClosedAt(),
                    record.getOpenedBy().getUsername(),
                    record.getClosedBy() == null ? null : record.getClosedBy().getUsername()
            );
        }
    }
}
