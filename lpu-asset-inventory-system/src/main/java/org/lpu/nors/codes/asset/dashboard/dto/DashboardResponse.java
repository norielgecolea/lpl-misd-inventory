package org.lpu.nors.codes.asset.dashboard.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DashboardResponse(
        long totalAssets,
        long inService,
        long inStock,
        long inStorage,
        long inRepair,
        long pendingDisposal,
        long disposed,
        long retired,
        long lost,
        long assigned,
        long unassigned,
        long personnel,
        long departments,
        long locations,
        List<CountItem> byCategory,
        List<CountItem> byType,
        List<CountItem> byDepartment,
        List<CountItem> byLocation,
        List<EndOfLifeItem> nearingEndOfLife,
        List<WarrantyItem> warrantyExpiring
) {
    public record CountItem(String key, String label, long count) {
    }

    public record EndOfLifeItem(
            UUID id,
            String assetTag,
            String description,
            String departmentName,
            LocalDate acquiredOn,
            LocalDate endOfLife,
            boolean past
    ) {
    }

    public record WarrantyItem(
            UUID id,
            String assetTag,
            String description,
            String departmentName,
            LocalDate warrantyEnd,
            boolean past
    ) {
    }
}
