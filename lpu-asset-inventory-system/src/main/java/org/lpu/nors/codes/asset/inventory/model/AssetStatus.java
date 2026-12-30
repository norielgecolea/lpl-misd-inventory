package org.lpu.nors.codes.asset.inventory.model;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum AssetStatus {
    IN_STOCK,
    IN_SERVICE,
    IN_REPAIR,
    PENDING_DISPOSAL,
    DISPOSED,
    LOST;

    @JsonCreator
    public static AssetStatus fromJson(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return switch (value.trim()) {
            case "IN_STORAGE" -> IN_STOCK;
            case "RETIRED" -> DISPOSED;
            default -> AssetStatus.valueOf(value.trim());
        };
    }

    public boolean isClosed() {
        return this == DISPOSED;
    }

    public boolean blocksAssignment() {
        return this == DISPOSED || this == PENDING_DISPOSAL || this == LOST || this == IN_REPAIR;
    }
}
