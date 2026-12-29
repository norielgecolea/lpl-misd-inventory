package org.lpu.nors.codes.asset.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetCategory;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.model.ComputerSpecification;
import org.lpu.nors.codes.asset.inventory.model.FormFactor;

public final class AssetDtos {

    private AssetDtos() {
    }

    public record ComputerSpecificationRequest(
            @NotNull FormFactor formFactor,
            @Size(max = 150) String processor,
            @Size(max = 80) String memory,
            @Size(max = 80) String storage,
            @Size(max = 120) String operatingSystem,
            @Size(max = 120) String hostname,
            @Size(max = 40) String macAddress
    ) {
    }

    public record ComputerSpecificationResponse(
            FormFactor formFactor,
            String processor,
            String memory,
            String storage,
            String operatingSystem,
            String hostname,
            String macAddress
    ) {
        public static ComputerSpecificationResponse from(ComputerSpecification specification) {
            if (specification == null) {
                return null;
            }
            return new ComputerSpecificationResponse(
                    specification.getFormFactor(),
                    specification.getProcessor(),
                    specification.getMemory(),
                    specification.getStorage(),
                    specification.getOperatingSystem(),
                    specification.getHostname(),
                    specification.getMacAddress()
            );
        }
    }

    public record AssetRequest(
            @NotBlank @Size(max = 60) String assetTag,
            @NotNull AssetCategory category,
            @NotBlank @Size(max = 300) String description,
            @Size(max = 120) String brand,
            @Size(max = 120) String model,
            @Size(max = 120) String serialNumber,
            @NotNull UUID departmentId,
            @NotNull AssetStatus status,
            LocalDate acquiredOn,
            @Size(max = 4000) String notes,
            @Valid ComputerSpecificationRequest specification,
            Boolean includeMouse,
            Boolean includeKeyboard,
            Boolean includeMonitor
    ) {
    }

    public record AssetResponse(
            UUID id,
            String assetTag,
            AssetCategory category,
            String description,
            String brand,
            String model,
            String serialNumber,
            UUID departmentId,
            String departmentName,
            AssetStatus status,
            LocalDate acquiredOn,
            String notes,
            Instant retiredAt,
            ComputerSpecificationResponse specification,
            UUID custodianId,
            String custodianName,
            String custodianEmployeeNo
    ) {
        public static AssetResponse from(
                Asset asset,
                UUID custodianId,
                String custodianName,
                String custodianEmployeeNo
        ) {
            return new AssetResponse(
                    asset.getId(),
                    asset.getAssetTag(),
                    asset.getCategory(),
                    asset.getDescription(),
                    asset.getBrand(),
                    asset.getModel(),
                    asset.getSerialNumber(),
                    asset.getDepartment().getId(),
                    asset.getDepartment().getName(),
                    asset.getStatus(),
                    asset.getAcquiredOn(),
                    asset.getNotes(),
                    asset.getRetiredAt(),
                    ComputerSpecificationResponse.from(asset.getSpecification()),
                    custodianId,
                    custodianName,
                    custodianEmployeeNo
            );
        }
    }

    public record RetireAssetRequest(@Size(max = 300) String reason) {
    }

    public record UnretireAssetRequest(AssetStatus status) {
    }
}
