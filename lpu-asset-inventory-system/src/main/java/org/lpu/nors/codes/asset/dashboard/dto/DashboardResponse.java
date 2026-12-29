package org.lpu.nors.codes.asset.dashboard.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DashboardResponse(
        long totalAssets,
        long inService,
        long inStorage,
        long retired,
        long assigned,
        long unassigned,
        long personnel,
        long departments,
        List<CountItem> byCategory,
        List<CountItem> byDepartment,
        List<EndOfLifeItem> nearingEndOfLife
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
}
