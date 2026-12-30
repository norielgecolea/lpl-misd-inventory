package org.lpu.nors.codes.asset.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.lpu.nors.codes.asset.inventory.model.AssetGroup;
import org.lpu.nors.codes.asset.inventory.model.AssetType;

public final class AssetTypeDtos {

    private AssetTypeDtos() {
    }

    public record AssetTypeRequest(
            @NotBlank @Size(max = 40) String code,
            @NotBlank @Size(max = 120) String name,
            @NotNull AssetGroup assetGroup,
            @Min(1) @Max(30) int usefulLifeYears,
            boolean requiresComputerSpec,
            boolean active
    ) {
    }

    public record AssetTypeResponse(
            UUID id,
            String code,
            String name,
            AssetGroup assetGroup,
            int usefulLifeYears,
            boolean requiresComputerSpec,
            boolean active
    ) {
        public static AssetTypeResponse from(AssetType type) {
            return new AssetTypeResponse(
                    type.getId(),
                    type.getCode(),
                    type.getName(),
                    type.getAssetGroup(),
                    type.getUsefulLifeYears(),
                    type.isRequiresComputerSpec(),
                    type.isActive()
            );
        }
    }
}
