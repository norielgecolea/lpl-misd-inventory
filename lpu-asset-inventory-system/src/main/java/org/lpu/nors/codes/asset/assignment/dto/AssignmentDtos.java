package org.lpu.nors.codes.asset.assignment.dto;

import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.assignment.model.AssetAssignment;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetCategory;

public final class AssignmentDtos {

    private AssignmentDtos() {
    }

    public record AssignAssetRequest(
            UUID personnelId,
            @Size(max = 50) String employeeNo,
            @Size(max = 300) String remarks
    ) {
    }

    public record ReleaseAssignmentRequest(@Size(max = 300) String reason) {
    }

    public record AssignmentResponse(
            UUID id,
            UUID assetId,
            String assetTag,
            UUID personnelId,
            String employeeNo,
            String personnelName,
            Instant assignedAt,
            Instant releasedAt,
            String assignedBy,
            String releasedBy,
            String releaseReason,
            boolean active
    ) {
        public static AssignmentResponse from(AssetAssignment assignment) {
            return new AssignmentResponse(
                    assignment.getId(),
                    assignment.getAsset().getId(),
                    assignment.getAsset().getAssetTag(),
                    assignment.getPersonnel().getId(),
                    assignment.getPersonnel().getEmployeeNo(),
                    assignment.getPersonnel().getName(),
                    assignment.getAssignedAt(),
                    assignment.getReleasedAt(),
                    assignment.getAssignedBy().getUsername(),
                    assignment.getReleasedBy() == null ? null : assignment.getReleasedBy().getUsername(),
                    assignment.getReleaseReason(),
                    assignment.getReleasedAt() == null
            );
        }
    }

    public record HeldAsset(
            UUID assignmentId,
            UUID assetId,
            String assetTag,
            AssetCategory category,
            String description,
            Instant assignedAt
    ) {
        public static HeldAsset from(AssetAssignment assignment) {
            Asset asset = assignment.getAsset();
            return new HeldAsset(
                    assignment.getId(),
                    asset.getId(),
                    asset.getAssetTag(),
                    asset.getCategory(),
                    asset.getDescription(),
                    assignment.getAssignedAt()
            );
        }
    }

    public record EmployeeAccountability(
            UUID personnelId,
            String employeeNo,
            String name,
            String departmentName,
            List<HeldAsset> assets
    ) {
    }

    public record DepartmentAccountability(
            UUID departmentId,
            String departmentName,
            List<EmployeeAccountability> employees
    ) {
    }
}
